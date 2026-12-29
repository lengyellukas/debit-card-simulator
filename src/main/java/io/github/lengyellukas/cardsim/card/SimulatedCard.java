package io.github.lengyellukas.cardsim.card;

import io.github.lengyellukas.cardsim.emv.DataObjectList;
import io.github.lengyellukas.cardsim.emv.EmvCrypto;
import io.github.lengyellukas.cardsim.emv.Hex;
import io.github.lengyellukas.cardsim.emv.Tag;
import io.github.lengyellukas.cardsim.emv.Tlv;
import java.security.MessageDigest;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Map;

/**
 * A chip card in software. Like a real one, it only answers byte commands (APDUs) and never
 * reveals its key. See SOURCES.md, rules F1 to F4.
 */
public final class SimulatedCard {
    /** Fields that the card asks for before the first cryptogram. */
    private static final byte[] CDOL1 = Hex.decode("9F0206 9F0306 9F1A02 9505 5F2A02 9A03 9C01 9F3704");
    /** Fields that the card asks for before the second one: the bank's answer. */
    private static final byte[] CDOL2 = Hex.decode("910A 8A02");
    private static final byte[] AIP = Hex.decode("0000");
    /** File 1, records 1 to 1, none of them used for offline data authentication. */
    private static final byte[] AFL = Hex.decode("08010100");
    /** Made-up content. Real issuers define their own format for this field. */
    private static final byte[] ISSUER_APPLICATION_DATA = Hex.decode("0101");
    private static final byte[] OK = Hex.decode("9000");

    private final String pan;
    private final String panSequenceNumber;
    private final YearMonth expiry;
    private final byte[] cardKey;
    private int atc;
    private byte[] signedData;
    private byte[] requestCryptogram;

    public SimulatedCard(String pan, String panSequenceNumber, YearMonth expiry, byte[] cardKey) {
        this.pan = pan;
        this.panSequenceNumber = panSequenceNumber;
        this.expiry = expiry;
        this.cardKey = cardKey.clone();
    }

    /** Handles one command and returns the response data followed by two status bytes. */
    public byte[] transmit(byte[] command) {
        int instruction = ((command[0] & 0xFF) << 8) | (command[1] & 0xFF);
        return switch (instruction) {
            case 0x80A8 -> getProcessingOptions();
            case 0x00B2 -> readRecord(command[2], command[3]);
            case 0x80AE -> generateCryptogram(command);
            default -> Hex.decode("6D00"); // instruction not supported
        };
    }

    private byte[] getProcessingOptions() {
        atc++;
        signedData = null;
        requestCryptogram = null;
        return ok(Tlv.encode(Tag.RESPONSE_TEMPLATE, Hex.concat(
                Tlv.encode(Tag.AIP, AIP),
                Tlv.encode(Tag.AFL, AFL))));
    }

    private byte[] readRecord(byte record, byte reference) {
        if (record != 1 || reference != 0x0C) {
            return Hex.decode("6A83"); // record not found
        }
        String paddedPan = pan.length() % 2 == 0 ? pan : pan + "F";
        String expiryDate = "%02d%02d%02d".formatted(
                expiry.getYear() % 100, expiry.getMonthValue(), expiry.lengthOfMonth());
        return ok(Tlv.encode(Tag.RECORD_TEMPLATE, Hex.concat(
                Tlv.encode(Tag.PAN, Hex.decode(paddedPan)),
                Tlv.encode(Tag.EXPIRY_DATE, Hex.decode(expiryDate)),
                Tlv.encode(Tag.PAN_SEQUENCE_NUMBER, Hex.decode(panSequenceNumber)),
                Tlv.encode(Tag.CDOL1, CDOL1),
                Tlv.encode(Tag.CDOL2, CDOL2))));
    }

    private byte[] generateCryptogram(byte[] command) {
        if (atc == 0) {
            return Hex.decode("6985"); // conditions of use not satisfied
        }
        int requestedType = command[2] & 0xC0;
        byte[] data = Arrays.copyOfRange(command, 5, 5 + (command[4] & 0xFF));
        return requestCryptogram == null ? first(data) : second(requestedType, data);
    }

    /** This card always wants the bank to decide, so it answers with a request cryptogram (ARQC). */
    private byte[] first(byte[] cdol1Data) {
        signedData = Hex.concat(cdol1Data, AIP, atcBytes(), ISSUER_APPLICATION_DATA);
        requestCryptogram = EmvCrypto.cryptogram(sessionKey(), signedData);
        return cryptogramResponse(CryptogramType.ARQC, requestCryptogram);
    }

    /** Checks that the answer really came from the bank, then confirms or declines. */
    private byte[] second(int requestedType, byte[] cdol2Data) {
        Map<Integer, byte[]> fields = DataObjectList.parse(CDOL2).split(cdol2Data);
        byte[] issuerData = fields.get(Tag.ISSUER_AUTHENTICATION_DATA);
        byte[] responseCode = fields.get(Tag.AUTHORISATION_RESPONSE_CODE);
        byte[] expected = Hex.concat(
                EmvCrypto.responseCryptogram(sessionKey(), requestCryptogram, responseCode), responseCode);

        boolean genuine = MessageDigest.isEqual(expected, issuerData);
        boolean approved = Arrays.equals(responseCode, new byte[] {'0', '0'});
        CryptogramType type = genuine && approved && requestedType == CryptogramType.TC.bits()
                ? CryptogramType.TC
                : CryptogramType.AAC;
        byte[] cryptogram = EmvCrypto.cryptogram(sessionKey(), Hex.concat(signedData, responseCode));
        requestCryptogram = null;
        return cryptogramResponse(type, cryptogram);
    }

    private byte[] cryptogramResponse(CryptogramType type, byte[] cryptogram) {
        return ok(Tlv.encode(Tag.RESPONSE_TEMPLATE, Hex.concat(
                Tlv.encode(Tag.CRYPTOGRAM_INFORMATION_DATA, new byte[] {(byte) type.bits()}),
                Tlv.encode(Tag.ATC, atcBytes()),
                Tlv.encode(Tag.APPLICATION_CRYPTOGRAM, cryptogram),
                Tlv.encode(Tag.ISSUER_APPLICATION_DATA, ISSUER_APPLICATION_DATA))));
    }

    private byte[] sessionKey() {
        return EmvCrypto.deriveSessionKey(cardKey, atcBytes());
    }

    private byte[] atcBytes() {
        return new byte[] {(byte) (atc >> 8), (byte) atc};
    }

    private static byte[] ok(byte[] data) {
        return Hex.concat(data, OK);
    }
}
