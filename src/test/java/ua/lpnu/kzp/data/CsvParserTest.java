package ua.lpnu.kzp.data;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link CsvParser} (#84).
 */
class CsvParserTest {

    @Test
    void plainRecord() throws DataStorageException {
        assertEquals(List.of("Миші", "Миша M", "8000.0", "5", "12"), CsvParser.parse("Миші,Миша M,8000.0,5,12"));
    }

    @Test
    void emptyFieldsAreKept() throws DataStorageException {
        assertEquals(List.of("a", "", "b"), CsvParser.parse("a,,b"));
        assertEquals(List.of("", "", ""), CsvParser.parse(",,"));
        assertEquals(List.of("a", ""), CsvParser.parse("a,"));
    }

    @Test
    void quotedFieldMayContainAComma() throws DataStorageException {
        assertEquals(List.of("a", "b,c", "d"), CsvParser.parse("a,\"b,c\",d"));
    }

    @Test
    void doubledQuoteInsideQuotesIsOneQuote() throws DataStorageException {
        assertEquals(List.of("say \"hi\"", ""), CsvParser.parse("\"say \"\"hi\"\"\",\"\""));
    }

    @Test
    void lineBreakInsideQuotesIsKeptAsWritten() throws DataStorageException {
        assertEquals(List.of("a\nb", "c\r\nd", "e"), CsvParser.parse("\"a\nb\",\"c\r\nd\",e"));
    }

    @Test
    void recordsAreSeparatedByLfCrlfAndCr() throws DataStorageException {
        assertEquals(
                List.of(List.of("a", "1"), List.of("b", "2"), List.of("c", "3"), List.of("d", "4")),
                CsvParser.parseDocument("a,1\nb,2\r\nc,3\rd,4"));
    }

    @Test
    void lineBreakAfterAQuotedFieldEndsTheRecord() throws DataStorageException {
        assertEquals(List.of(List.of("a,b"), List.of("c")), CsvParser.parseDocument("\"a,b\"\r\nc"));
    }

    @Test
    void noEmptyRecordAfterTheLastLineBreak() throws DataStorageException {
        assertEquals(List.of(List.of("a", "1"), List.of("b", "2")), CsvParser.parseDocument("a,1\nb,2\n"));
        assertEquals(List.of(List.of("a", "1")), CsvParser.parseDocument("a,1\r\n"));
    }

    @Test
    void emptyLineInTheMiddleIsARecordWithOneEmptyField() throws DataStorageException {
        assertEquals(List.of(List.of("a"), List.of(""), List.of("b")), CsvParser.parseDocument("a\n\nb"));
    }

    @Test
    void emptyTextGivesNoRecords() throws DataStorageException {
        assertTrue(CsvParser.parseDocument("").isEmpty());
    }

    @Test
    void nullTextIsRejected() {
        assertThrows(DataStorageException.class, () -> CsvParser.parseDocument(null));
        assertThrows(DataStorageException.class, () -> CsvParser.parse(null));
    }

    @Test
    void unclosedQuoteIsRejected() {
        DataStorageException e = assertThrows(DataStorageException.class, () -> CsvParser.parse("a,\"b,c"));

        assertEquals("Unclosed quote in CSV record 1", e.getMessage());
        assertNull(e.getCause());
    }

    @Test
    void characterAfterAClosingQuoteIsRejected() {
        DataStorageException e = assertThrows(DataStorageException.class, () -> CsvParser.parse("\"ab\"c,d"));

        assertEquals("Unexpected character 'c' after a closing quote in CSV record 1", e.getMessage());
    }

    @Test
    void quoteInsideAnUnquotedFieldIsLiteral() throws DataStorageException {
        assertEquals(List.of("15\" monitor", "x\"\""), CsvParser.parse("15\" monitor,x\"\""));
    }

    @Test
    void parseAcceptsOneRecordWithATrailingLineBreak() throws DataStorageException {
        assertEquals(List.of("a", "b"), CsvParser.parse("a,b\n"));
    }

    @Test
    void parseRejectsTwoRecordsAndNone() {
        DataStorageException two = assertThrows(DataStorageException.class, () -> CsvParser.parse("a,b\nc,d"));
        DataStorageException none = assertThrows(DataStorageException.class, () -> CsvParser.parse(""));

        assertEquals("Expected exactly one CSV record, got 2", two.getMessage());
        assertEquals("Expected exactly one CSV record, got 0", none.getMessage());
    }

    @Test
    void resultIsUnmodifiable() throws DataStorageException {
        List<List<String>> records = CsvParser.parseDocument("a,b");

        assertThrows(UnsupportedOperationException.class, () -> records.add(List.of()));
        assertThrows(UnsupportedOperationException.class, () -> records.get(0).set(0, "x"));
    }
}
