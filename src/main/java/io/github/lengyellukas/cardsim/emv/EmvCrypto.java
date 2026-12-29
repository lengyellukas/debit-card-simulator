package io.github.lengyellukas.cardsim.emv;

import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/**
 * The cryptography behind a chip payment, using two-key Triple DES.
 *
 * <pre>
 * issuer master key --(card number)--> card key --(transaction counter)--> session key
 * session key + transaction data --> cryptogram
 * </pre>
 *
 * The bank only stores the master key. It can recreate any card's key when it needs it.
 * See SOURCES.md, rules C1 to C4.
 */
public final class EmvCrypto {
    private EmvCrypto() {}

    /** Rule C1: the card's own key, from the issuer master key and the card number ("Option A"). */
    public static byte[] deriveCardKey(byte[] issuerMasterKey, String pan, String panSequenceNumber) {
        if (pan.length() > 16) {
            throw new IllegalArgumentException("Option A is for card numbers of up to 16 digits");
        }
        String digits = pan + panSequenceNumber;
        String last16 = digits.length() >= 16
                ? digits.substring(digits.length() - 16)
                : "0".repeat(16 - digits.length()) + digits;
        byte[] left = Hex.decode(last16);
        byte[] right = new byte[8];
        for (int i = 0; i < 8; i++) {
            right[i] = (byte) (left[i] ^ 0xFF);
        }
        return withOddParity(tripleDes(issuerMasterKey, Hex.concat(left, right)));
    }

    /** Rule C2: a fresh key for each transaction, from the card key and the counter (ATC). */
    public static byte[] deriveSessionKey(byte[] cardKey, byte[] atc) {
        byte[] left = {atc[0], atc[1], (byte) 0xF0, 0, 0, 0, 0, 0};
        byte[] right = {atc[0], atc[1], (byte) 0x0F, 0, 0, 0, 0, 0};
        return withOddParity(tripleDes(cardKey, Hex.concat(left, right)));
    }

    /**
     * Rule C3: the cryptogram. Pads with 80 00.., chains single DES with the left half of the key,
     * then finishes the last block with the right and left halves (ISO/IEC 9797-1 algorithm 3).
     */
    public static byte[] cryptogram(byte[] sessionKey, byte[] data) {
        byte[] padded = Arrays.copyOf(data, (data.length / 8 + 1) * 8);
        padded[data.length] = (byte) 0x80;

        byte[] leftKey = Arrays.copyOfRange(sessionKey, 0, 8);
        byte[] rightKey = Arrays.copyOfRange(sessionKey, 8, 16);
        byte[] block = new byte[8];
        for (int pos = 0; pos < padded.length; pos += 8) {
            block = des(Cipher.ENCRYPT_MODE, leftKey, xor(block, Arrays.copyOfRange(padded, pos, pos + 8)));
        }
        return des(Cipher.ENCRYPT_MODE, leftKey, des(Cipher.DECRYPT_MODE, rightKey, block));
    }

    /** Rule C4: the bank's signed answer (ARPC, method 1), so the card knows the reply is genuine. */
    public static byte[] responseCryptogram(byte[] sessionKey, byte[] requestCryptogram, byte[] responseCode) {
        return tripleDes(sessionKey, xor(requestCryptogram, Arrays.copyOf(responseCode, 8)));
    }

    private static byte[] xor(byte[] a, byte[] b) {
        byte[] out = new byte[8];
        for (int i = 0; i < 8; i++) {
            out[i] = (byte) (a[i] ^ b[i]);
        }
        return out;
    }

    /** DES keys use the lowest bit of each byte as a check bit. */
    private static byte[] withOddParity(byte[] key) {
        for (int i = 0; i < key.length; i++) {
            if (Integer.bitCount(key[i] & 0xFF) % 2 == 0) {
                key[i] ^= 1;
            }
        }
        return key;
    }

    private static byte[] tripleDes(byte[] key, byte[] data) {
        byte[] threePartKey = Hex.concat(key, Arrays.copyOf(key, 8));
        return run("DESede", Cipher.ENCRYPT_MODE, threePartKey, data);
    }

    private static byte[] des(int mode, byte[] key, byte[] data) {
        return run("DES", mode, key, data);
    }

    private static byte[] run(String algorithm, int mode, byte[] key, byte[] data) {
        try {
            Cipher cipher = Cipher.getInstance(algorithm + "/ECB/NoPadding");
            cipher.init(mode, new SecretKeySpec(key, algorithm));
            return cipher.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
