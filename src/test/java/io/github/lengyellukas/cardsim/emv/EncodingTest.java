package io.github.lengyellukas.cardsim.emv;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;

class EncodingTest {
    @Test
    void readsBackOneAndTwoByteTagsAndLongValues() {
        byte[] longValue = new byte[200];
        Map<Integer, byte[]> fields = Tlv.parse(Hex.concat(
                Tlv.encode(Tag.ATC, Hex.decode("0001")), Tlv.encode(Tag.RECORD_TEMPLATE, longValue)));
        assertEquals("0001", Hex.encode(fields.get(Tag.ATC)));
        assertArrayEquals(longValue, fields.get(Tag.RECORD_TEMPLATE));
    }

    @Test
    void rejectsAFieldThatIsCutShort() {
        assertThrows(IllegalArgumentException.class, () -> Tlv.parse(Hex.decode("9F360200")));
        assertThrows(IllegalArgumentException.class, () -> Tlv.parse(Hex.decode("9F")));
    }

    @Test
    void dataObjectListKeepsItsOrderAndSendsZerosForMissingFields() {
        DataObjectList list = DataObjectList.parse(Hex.decode("9A03 9505 9C01"));
        byte[] built = list.build(Map.of(
                Tag.TRANSACTION_TYPE, Hex.decode("20"), Tag.TRANSACTION_DATE, Hex.decode("270104")));
        assertEquals("270104000000000020", Hex.encode(built));
    }
}
