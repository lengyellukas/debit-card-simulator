package io.github.lengyellukas.cardsim.issuer;

import java.nio.charset.StandardCharsets;

/** The two-character answers a bank gives. See SOURCES.md, rule A1. */
public enum ResponseCode {
    APPROVED("00"),
    INVALID_CARD_NUMBER("14"),
    INSUFFICIENT_FUNDS("51"),
    EXPIRED_CARD("54"),
    RESTRICTED_CARD("62"),
    SECURITY_VIOLATION("63"),
    CRYPTOGRAPHIC_FAILURE("88");

    private final String code;

    ResponseCode(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public byte[] bytes() {
        return code.getBytes(StandardCharsets.US_ASCII);
    }
}
