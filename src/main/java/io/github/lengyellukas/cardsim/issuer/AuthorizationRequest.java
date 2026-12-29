package io.github.lengyellukas.cardsim.issuer;

import io.github.lengyellukas.cardsim.emv.Hex;
import io.github.lengyellukas.cardsim.emv.Tag;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;

/**
 * What the bank receives. In step 2 of the project this will travel as an ISO 8583 message.
 *
 * <p>The amount, date and counter are read from the signed bytes and nowhere else. If they were
 * also sent separately, someone could change the separate copy without breaking the cryptogram.
 *
 * @param reference  chosen by the terminal, so that both sides can talk about this request later
 * @param signedData exactly the bytes that the card signed (SOURCES.md, rule C5)
 */
public record AuthorizationRequest(
        String reference, String pan, String panSequenceNumber, byte[] cryptogram, byte[] signedData) {

    public static AuthorizationRequest from(String reference, Map<Integer, byte[]> fields) {
        return new AuthorizationRequest(
                reference,
                Hex.encode(fields.get(Tag.PAN)).replace("F", ""),
                Hex.encode(fields.get(Tag.PAN_SEQUENCE_NUMBER)),
                fields.get(Tag.APPLICATION_CRYPTOGRAM),
                Hex.concat(
                        fields.get(Tag.AMOUNT_AUTHORISED),        // bytes 0 to 5
                        fields.get(Tag.AMOUNT_OTHER),             // 6 to 11
                        fields.get(Tag.TERMINAL_COUNTRY_CODE),    // 12 to 13
                        fields.get(Tag.TVR),                      // 14 to 18
                        fields.get(Tag.CURRENCY_CODE),            // 19 to 20
                        fields.get(Tag.TRANSACTION_DATE),         // 21 to 23
                        fields.get(Tag.TRANSACTION_TYPE),         // 24
                        fields.get(Tag.UNPREDICTABLE_NUMBER),     // 25 to 28
                        fields.get(Tag.AIP),                      // 29 to 30
                        fields.get(Tag.ATC),                      // 31 to 32
                        fields.get(Tag.ISSUER_APPLICATION_DATA)));
    }

    public long amountInCents() {
        return Hex.parseNumeric(Arrays.copyOfRange(signedData, 0, 6));
    }

    public LocalDate date() {
        String date = Hex.encode(Arrays.copyOfRange(signedData, 21, 24));
        return LocalDate.of(2000 + Integer.parseInt(date.substring(0, 2)),
                Integer.parseInt(date.substring(2, 4)), Integer.parseInt(date.substring(4, 6)));
    }

    public byte[] atc() {
        return Arrays.copyOfRange(signedData, 31, 33);
    }
}
