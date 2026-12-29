package io.github.lengyellukas.cardsim.emv;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Checks our cryptography against examples published by others. Links are in SOURCES.md. */
class EmvCryptoTest {
    private static final byte[] TEST_KEY = Hex.decode("0123456789ABCDEFFEDCBA9876543210");

    @Test
    void matchesTheAwsPaymentCryptographyExample() {
        byte[] cardKey = EmvCrypto.deriveCardKey(TEST_KEY, "9137631040001422", "01");
        byte[] sessionKey = EmvCrypto.deriveSessionKey(cardKey, Hex.decode("000B"));
        // AWS shows the data with its padding (80 and zeros) already added. We add our own.
        byte[] padded = Hex.decode("00000000170000000000000008400080008000084016051700000000093800000B"
                + "1F2201030000000000000000000000000000000000000000000000000000008000000000000000");
        byte[] data = Arrays.copyOf(padded, 64);
        assertEquals((byte) 0x80, padded[64]);
        assertEquals("61EDCC708B4C97B4", Hex.encode(EmvCrypto.cryptogram(sessionKey, data)));
    }

    @Test
    void matchesTheIdnteqExample() {
        byte[] cardKey = Hex.decode("13FD323701FBFEE07C49DF575D9B1A62");
        byte[] data = Hex.decode("000000001000000000000008400000000000098000000000000825000100");
        byte[] sessionKey = EmvCrypto.deriveSessionKey(cardKey, Hex.decode("0001"));
        assertEquals("AD2EC3522E88CDED", Hex.encode(EmvCrypto.cryptogram(sessionKey, data)));
    }

    @Test
    void matchesThePayProbeExampleIncludingTheSessionKey() {
        byte[] sessionKey = EmvCrypto.deriveSessionKey(TEST_KEY, Hex.decode("0001"));
        assertEquals("858C34707F67D50845F8296EF19BBFFD", Hex.encode(sessionKey));
        byte[] data = Hex.decode(
                "000000002000000000000000012400000080000124110309003804823E5800000106011203A00000");
        assertEquals("81ECF67932FB64D6", Hex.encode(EmvCrypto.cryptogram(sessionKey, data)));
    }

    @Test
    void responseCryptogramMatchesThePyemvExample() {
        byte[] sessionKey = Hex.decode("AAAAAAAAAAAAAAAABBBBBBBBBBBBBBBB");
        assertEquals("F5E6F44147E2F1B0", Hex.encode(EmvCrypto.responseCryptogram(
                sessionKey, Hex.decode("1234567890ABCDEF"), Hex.decode("0000"))));
    }
}
