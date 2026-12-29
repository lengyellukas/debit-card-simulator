package io.github.lengyellukas.cardsim.emv;

/** The EMV data elements this simulator uses. See SOURCES.md, rule S3. */
public final class Tag {
    public static final int PAN = 0x5A;
    public static final int EXPIRY_DATE = 0x5F24;
    public static final int CURRENCY_CODE = 0x5F2A;
    public static final int PAN_SEQUENCE_NUMBER = 0x5F34;
    public static final int RECORD_TEMPLATE = 0x70;
    public static final int RESPONSE_TEMPLATE = 0x77;
    public static final int AIP = 0x82;
    public static final int COMMAND_TEMPLATE = 0x83;
    public static final int AUTHORISATION_RESPONSE_CODE = 0x8A;
    public static final int CDOL1 = 0x8C;
    public static final int CDOL2 = 0x8D;
    public static final int ISSUER_AUTHENTICATION_DATA = 0x91;
    public static final int AFL = 0x94;
    public static final int TVR = 0x95;
    public static final int TRANSACTION_DATE = 0x9A;
    public static final int TRANSACTION_TYPE = 0x9C;
    public static final int AMOUNT_AUTHORISED = 0x9F02;
    public static final int AMOUNT_OTHER = 0x9F03;
    public static final int ISSUER_APPLICATION_DATA = 0x9F10;
    public static final int TERMINAL_COUNTRY_CODE = 0x9F1A;
    public static final int APPLICATION_CRYPTOGRAM = 0x9F26;
    public static final int CRYPTOGRAM_INFORMATION_DATA = 0x9F27;
    public static final int ATC = 0x9F36;
    public static final int UNPREDICTABLE_NUMBER = 0x9F37;

    private Tag() {}
}
