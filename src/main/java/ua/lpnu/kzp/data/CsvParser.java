package ua.lpnu.kzp.data;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses comma-separated text with quoted fields, the format that {@link CsvExporter} writes.
 *
 * <p>A field that starts with {@code "} is quoted: it may contain commas and line breaks, and
 * {@code ""} stands for one quote. In an unquoted field a quote is an ordinary character. LF, CR
 * and CRLF outside quotes end a record; a line break at the very end does not start another
 * record.</p>
 */
public final class CsvParser {

    private static final char COMMA = ',';
    private static final char QUOTE = '"';
    private static final char CR = '\r';
    private static final char LF = '\n';

    private CsvParser() {
    }

    /**
     * Parses text that must hold exactly one record.
     *
     * @return the fields of the record, unmodifiable
     * @throws DataStorageException if the text is null, malformed or does not hold exactly one record
     */
    public static List<String> parse(String line) throws DataStorageException {
        List<List<String>> records = parseDocument(line);
        if (records.size() != 1) {
            throw new DataStorageException("Expected exactly one CSV record, got " + records.size());
        }
        return records.get(0);
    }

    /**
     * Parses all records of the text.
     *
     * @return the records in text order, each an unmodifiable list of fields; empty for empty text
     * @throws DataStorageException if the text is null, has an unclosed quote or a character after
     *                              a closing quote
     */
    public static List<List<String>> parseDocument(String text) throws DataStorageException {
        if (text == null) {
            throw new DataStorageException("CSV text must not be null");
        }
        return new Machine(text).run();
    }

    private enum State {
        /** Nothing of the current field has been read. */
        FIELD_START,
        /** Inside a field that did not start with a quote. */
        UNQUOTED,
        /** Inside a quoted field. */
        QUOTED,
        /** Right after a quote inside a quoted field: a closing quote or the first half of {@code ""}. */
        QUOTE_CLOSED
    }

    private static final class Machine {

        private final String text;
        private final List<List<String>> records = new ArrayList<>();
        private final List<String> record = new ArrayList<>();
        private final StringBuilder field = new StringBuilder();
        private State state = State.FIELD_START;
        private boolean recordStarted;
        private int position;

        Machine(String text) {
            this.text = text;
        }

        List<List<String>> run() throws DataStorageException {
            for (position = 0; position < text.length(); position++) {
                recordStarted = true;
                char c = text.charAt(position);
                switch (state) {
                    case FIELD_START -> atFieldStart(c);
                    case UNQUOTED -> inUnquoted(c);
                    case QUOTED -> inQuoted(c);
                    case QUOTE_CLOSED -> afterQuote(c);
                }
            }
            if (state == State.QUOTED) {
                throw new DataStorageException("Unclosed quote in CSV record " + (records.size() + 1));
            }
            if (recordStarted) {
                endRecord();
            }
            return List.copyOf(records);
        }

        private void atFieldStart(char c) {
            if (c == QUOTE) {
                state = State.QUOTED;
            } else {
                inUnquoted(c);
            }
        }

        private void inUnquoted(char c) {
            if (c == COMMA) {
                endField();
            } else if (c == CR || c == LF) {
                endLine(c);
            } else {
                field.append(c);
                state = State.UNQUOTED;
            }
        }

        private void inQuoted(char c) {
            if (c == QUOTE) {
                state = State.QUOTE_CLOSED;
            } else {
                field.append(c);
            }
        }

        private void afterQuote(char c) throws DataStorageException {
            if (c == QUOTE) {
                field.append(QUOTE);
                state = State.QUOTED;
            } else if (c == COMMA) {
                endField();
            } else if (c == CR || c == LF) {
                endLine(c);
            } else {
                throw new DataStorageException("Unexpected character '" + c + "' after a closing quote in CSV record "
                        + (records.size() + 1));
            }
        }

        private void endField() {
            record.add(field.toString());
            field.setLength(0);
            state = State.FIELD_START;
        }

        // CRLF is one line break: the LF after a CR is skipped here.
        private void endLine(char c) {
            if (c == CR && position + 1 < text.length() && text.charAt(position + 1) == LF) {
                position++;
            }
            endRecord();
        }

        private void endRecord() {
            endField();
            records.add(List.copyOf(record));
            record.clear();
            recordStarted = false;
        }
    }
}
