package io.github.lengyellukas.cardsim;

import io.github.lengyellukas.cardsim.emv.Hex;
import java.time.YearMonth;

/** All sample data in one place. TEST_DATA.md states where each value comes from. */
public final class TestData {
    /** Published Adyen test card: Visa debit, France, expiry 12/2030. */
    public static final String PAN = "4111112014267661";
    public static final YearMonth EXPIRY = YearMonth.of(2030, 12);
    public static final String PAN_SEQUENCE_NUMBER = "01";

    private TestData() {}

    /** A well-known test pattern, not a secret. Never use a key from source code in a real system. */
    public static byte[] issuerMasterKey() {
        return Hex.decode("0123456789ABCDEFFEDCBA9876543210");
    }
}
