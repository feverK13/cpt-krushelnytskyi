package ua.lpnu.kzp.data;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Renders objects as a JSON array through reflection over their {@link CsvColumn} fields.
 *
 * <p>The document is an array with one object per line, indented by two spaces; keys are the
 * {@link CsvColumn} values in the same order as the CSV columns (sorted by Java field name).
 * {@link System#lineSeparator()} ends every line, the last one included; an empty list gives
 * {@code []}. Numbers are written as plain decimals ({@code 30000.0}, {@code 10000000}),
 * {@code Boolean} as {@code true}/{@code false}, {@code null} as {@code null}, every other value as
 * a string of {@link String#valueOf}. Strings escape the quote, the backslash, backspace, form feed,
 * line feed, carriage return and tab with a backslash and a letter, and other characters below U+0020
 * as a backslash, {@code u} and four lower-case hex digits; all other characters, Cyrillic included,
 * are written as they are; keys are escaped the same way. Nested objects are not expanded: one record is one flat object.</p>
 *
 * @param <T> record type
 */
public final class JsonExporter<T> implements Exporter<T> {

    private static final String INDENT = "  ";

    private final Class<T> type;
    private final FieldLookup lookup;

    /**
     * Creates an exporter that caches the columns of {@code type}.
     *
     * @param type type whose annotated fields define the keys
     * @throws NullPointerException if {@code type} is null
     */
    public JsonExporter(Class<T> type) {
        this(type, FieldLookup.CACHED);
    }

    /**
     * Creates an exporter with the given field lookup mode.
     *
     * @param type   type whose annotated fields define the keys
     * @param lookup cached or uncached column resolution
     * @throws NullPointerException if an argument is null
     */
    public JsonExporter(Class<T> type, FieldLookup lookup) {
        this.type = Objects.requireNonNull(type, "type");
        this.lookup = Objects.requireNonNull(lookup, "lookup");
    }

    /**
     * {@inheritDoc}
     *
     * @throws DataStorageException if the type has no annotated field, a record is null, a field
     *                              cannot be read or a number is not finite
     */
    @Override
    public String render(List<? extends T> records) throws DataStorageException {
        Objects.requireNonNull(records, "records");
        List<AnnotatedFields.Column> columns = AnnotatedFields.of(type, lookup);
        String newline = System.lineSeparator();
        if (records.isEmpty()) {
            return "[]" + newline;
        }

        StringBuilder text = new StringBuilder("[").append(newline);
        for (int index = 0; index < records.size(); index++) {
            T record = records.get(index);
            if (record == null) {
                throw new DataStorageException("Record " + index + " is null");
            }
            text.append(INDENT).append('{');
            for (int i = 0; i < columns.size(); i++) {
                AnnotatedFields.Column column = columns.get(i);
                if (i > 0) {
                    text.append(", ");
                }
                text.append(quote(column.header())).append(": ").append(value(column, column.read(record)));
            }
            text.append('}');
            if (index < records.size() - 1) {
                text.append(',');
            }
            text.append(newline);
        }
        return text.append(']').append(newline).toString();
    }

    /** Returns {@code JSON}. */
    @Override
    public String formatName() {
        return "JSON";
    }

    private static String value(AnnotatedFields.Column column, Object value) throws DataStorageException {
        if (value == null) {
            return "null";
        }
        if (value instanceof Number number) {
            return column.plainNumber(number);
        }
        if (value instanceof Boolean flag) {
            return flag.toString();
        }
        return quote(String.valueOf(value));
    }

    private static String quote(String value) {
        StringBuilder text = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> text.append("\\\"");
                case '\\' -> text.append("\\\\");
                case '\b' -> text.append("\\b");
                case '\f' -> text.append("\\f");
                case '\n' -> text.append("\\n");
                case '\r' -> text.append("\\r");
                case '\t' -> text.append("\\t");
                default -> {
                    if (c < ' ') {
                        text.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        text.append(c);
                    }
                }
            }
        }
        return text.append('"').toString();
    }
}
