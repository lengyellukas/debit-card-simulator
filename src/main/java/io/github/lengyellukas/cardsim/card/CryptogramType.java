package io.github.lengyellukas.cardsim.card;

/** What the card is saying with its cryptogram. See SOURCES.md, rule F3. */
public enum CryptogramType {
    /** Declined. */
    AAC(0x00),
    /** Approved. */
    TC(0x40),
    /** "Ask my bank." */
    ARQC(0x80);

    private final int bits;

    CryptogramType(int bits) {
        this.bits = bits;
    }

    public int bits() {
        return bits;
    }

    public static CryptogramType fromBits(int value) {
        for (CryptogramType type : values()) {
            if (type.bits == (value & 0xC0)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Reserved cryptogram type");
    }
}
