package io.github.lengyellukas.cardsim.emv;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A data object list (DOL): the card's shopping list of fields that the terminal must send,
 * written as tag and length pairs. The answer is only the values, back to back.
 * See SOURCES.md, rule S2.
 */
public record DataObjectList(List<Entry> entries) {
    public record Entry(int tag, int length) {}

    public static DataObjectList parse(byte[] dol) {
        List<Entry> entries = new ArrayList<>();
        int pos = 0;
        while (pos < dol.length) {
            int tag = dol[pos++] & 0xFF;
            if ((tag & 0x1F) == 0x1F) {
                tag = (tag << 8) | (dol[pos++] & 0xFF);
            }
            entries.add(new Entry(tag, dol[pos++] & 0xFF));
        }
        return new DataObjectList(List.copyOf(entries));
    }

    public int totalLength() {
        return entries.stream().mapToInt(Entry::length).sum();
    }

    /** Builds the values in list order. A field the terminal does not have is sent as zeros. */
    public byte[] build(Map<Integer, byte[]> available) {
        byte[] out = new byte[totalLength()];
        int pos = 0;
        for (Entry entry : entries) {
            byte[] value = available.get(entry.tag());
            if (value != null) {
                // The standard also defines truncation and padding. Every length matches here,
                // so a mismatch is treated as a programming error.
                if (value.length != entry.length()) {
                    throw new IllegalArgumentException("Wrong length for tag %X".formatted(entry.tag()));
                }
                System.arraycopy(value, 0, out, pos, value.length);
            }
            pos += entry.length();
        }
        return out;
    }

    /** Splits received values back into named fields. */
    public Map<Integer, byte[]> split(byte[] values) {
        if (values.length != totalLength()) {
            throw new IllegalArgumentException("Expected " + totalLength() + " bytes, got " + values.length);
        }
        Map<Integer, byte[]> fields = new LinkedHashMap<>();
        int pos = 0;
        for (Entry entry : entries) {
            fields.put(entry.tag(), java.util.Arrays.copyOfRange(values, pos, pos + entry.length()));
            pos += entry.length();
        }
        return fields;
    }
}
