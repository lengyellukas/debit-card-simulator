package io.github.lengyellukas.cardsim.emv;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tag-length-value encoding: each field says what it is, how long it is, then its value.
 * Supports what this simulator needs: tags of one or two bytes, values up to 255 bytes.
 * See SOURCES.md, rule S1.
 */
public final class Tlv {
    private Tlv() {}

    public static byte[] encode(int tag, byte[] value) {
        byte[] tagBytes = tag > 0xFF
                ? new byte[] {(byte) (tag >> 8), (byte) tag}
                : new byte[] {(byte) tag};
        byte[] length;
        if (value.length < 0x80) {
            length = new byte[] {(byte) value.length};
        } else if (value.length <= 0xFF) {
            length = new byte[] {(byte) 0x81, (byte) value.length};
        } else {
            throw new IllegalArgumentException("Value too long: " + value.length + " bytes");
        }
        return Hex.concat(tagBytes, length, value);
    }

    /** Reads one level of fields. To look inside a template, parse its value again. */
    public static Map<Integer, byte[]> parse(byte[] data) {
        Map<Integer, byte[]> fields = new LinkedHashMap<>();
        int pos = 0;
        while (pos < data.length) {
            int tag = data[pos++] & 0xFF;
            // All five low bits set means that the tag continues in the next byte.
            if ((tag & 0x1F) == 0x1F) {
                int next = byteAt(data, pos++);
                if ((next & 0x80) != 0) {
                    throw new IllegalArgumentException("Tags longer than two bytes are not supported");
                }
                tag = (tag << 8) | next;
            }
            int length = byteAt(data, pos++);
            if (length == 0x81) {
                length = byteAt(data, pos++);
            } else if (length >= 0x80) {
                throw new IllegalArgumentException("Unsupported length form");
            }
            if (pos + length > data.length) {
                throw new IllegalArgumentException("Field %X is cut short".formatted(tag));
            }
            fields.put(tag, Arrays.copyOfRange(data, pos, pos + length));
            pos += length;
        }
        return fields;
    }

    private static int byteAt(byte[] data, int pos) {
        if (pos >= data.length) {
            throw new IllegalArgumentException("Data ends in the middle of a field");
        }
        return data[pos] & 0xFF;
    }
}
