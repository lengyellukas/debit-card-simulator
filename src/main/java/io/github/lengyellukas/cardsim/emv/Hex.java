package io.github.lengyellukas.cardsim.emv;

import java.io.ByteArrayOutputStream;
import java.util.HexFormat;

/** Small helpers for the hexadecimal and packed-digit formats used in card messages. */
public final class Hex {
    private static final HexFormat FORMAT = HexFormat.of().withUpperCase();

    private Hex() {}

    public static byte[] decode(String hex) {
        return FORMAT.parseHex(hex.replace(" ", ""));
    }

    public static String encode(byte[] bytes) {
        return FORMAT.formatHex(bytes);
    }

    public static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    /** Packs a number as decimal digits, two per byte, with leading zeros (EMV format "n"). */
    public static byte[] numeric(long value, int lengthInBytes) {
        String digits = Long.toString(value);
        int width = lengthInBytes * 2;
        if (value < 0 || digits.length() > width) {
            throw new IllegalArgumentException(value + " does not fit in " + lengthInBytes + " bytes");
        }
        return decode("0".repeat(width - digits.length()) + digits);
    }

    public static long parseNumeric(byte[] packed) {
        return Long.parseLong(encode(packed));
    }
}
