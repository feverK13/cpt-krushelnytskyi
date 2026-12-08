package ua.lpnu.kzp.data;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Renders objects as comma-separated text through reflection over their {@link CsvColumn} fields.
 *
 * <p>Columns are the annotated fields of the type and all its superclasses, sorted by Java field
 * name. The first line holds the headers. A value that contains a comma, a quote or a line break is
 * quoted with inner quotes doubled; {@link CsvParser} reads the result back. Every line, the last one
 * included, ends with {@link System#lineSeparator()}. A {@code null} value is an empty cell.</p>
 *
 * @param <T> record type
 */
public final class CsvExporter<T> implements Exporter<T> {

    private static final String QUOTE = "\"";

    private final Class<T> type;
    private final FieldLookup lookup;

    /**
     * Creates an exporter that caches the columns of {@code type}.
     *
     * @param type type whose annotated fields define the columns; an empty list still gets the header
     * @throws NullPointerException if {@code type} is null
     */
    public CsvExporter(Class<T> type) {
        this(type, FieldLookup.CACHED);
    }

    /**
     * Creates an exporter with the given field lookup mode.
     *
     * @param type   type whose annotated fields define the columns
     * @param lookup cached or uncached column resolution
     * @throws NullPointerException if an argument is null
     */
    public CsvExporter(Class<T> type, FieldLookup lookup) {
        this.type = Objects.requireNonNull(type, "type");
        this.lookup = Objects.requireNonNull(lookup, "lookup");
    }

    /**
     * Writes the header and one line per record to {@code path}, creating parent directories and
     * replacing an existing file; same as {@code new CsvExporter<>(type).export(path, records)}.
     *
     * @param path    target file
     * @param type    type whose annotated fields define the columns; an empty list still gets the header
     * @param records records to write, in order
     * @param <E>     record type
     * @throws NullPointerException if {@code path}, {@code type} or {@code records} is null
     * @throws DataStorageException if the type has no annotated field, a record is null, a field
     *                              cannot be read, a number is not finite or the file cannot be written
     */
    public static <E> void write(Path path, Class<E> type, List<? extends E> records) throws DataStorageException {
        Objects.requireNonNull(path, "path");
        new CsvExporter<>(type).export(path, records);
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

        StringBuilder text = new StringBuilder();
        List<String> headers = new ArrayList<>();
        for (AnnotatedFields.Column column : columns) {
            headers.add(column.header());
        }
        appendLine(text, headers);
        for (int index = 0; index < records.size(); index++) {
            T record = records.get(index);
            if (record == null) {
                throw new DataStorageException("Record " + index + " is null");
            }
            List<String> values = new ArrayList<>();
            for (AnnotatedFields.Column column : columns) {
                values.add(cell(column, column.read(record)));
            }
            appendLine(text, values);
        }
        return text.toString();
    }

    /** Returns {@code CSV}. */
    @Override
    public String formatName() {
        return "CSV";
    }

    private static String cell(AnnotatedFields.Column column, Object value) throws DataStorageException {
        if (value == null) {
            return "";
        }
        if (value instanceof Number number) {
            return column.plainNumber(number);
        }
        return String.valueOf(value);
    }

    private static void appendLine(StringBuilder text, List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(escape(values.get(i)));
        }
        text.append(System.lineSeparator());
    }

    private static String escape(String value) {
        if (value.contains(",") || value.contains(QUOTE) || value.contains("\r") || value.contains("\n")) {
            return QUOTE + value.replace(QUOTE, QUOTE + QUOTE) + QUOTE;
        }
        return value;
    }
}
