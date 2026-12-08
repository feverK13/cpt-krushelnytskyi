package ua.lpnu.kzp.data;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Writes objects to a comma-separated UTF-8 file through reflection over their {@link CsvColumn} fields.
 *
 * <p>Columns are the annotated fields of the type and all its superclasses, sorted by Java field
 * name. The first line holds the headers. A value that contains a comma, a quote or a line break is
 * quoted with inner quotes doubled; {@link CsvParser} reads the result back. Every line, the last one
 * included, ends with {@link System#lineSeparator()}.</p>
 */
public final class CsvExporter {

    private static final String QUOTE = "\"";

    private CsvExporter() {
    }

    /**
     * Writes the header and one line per record to {@code path}, creating parent directories and
     * replacing an existing file.
     *
     * @param path    target file
     * @param type    type whose annotated fields define the columns; an empty list still gets the header
     * @param records records to write, in order
     * @param <T>     record type
     * @throws NullPointerException if {@code path}, {@code type} or {@code records} is null
     * @throws DataStorageException if the type has no annotated field, a record is null, a field
     *                              cannot be read, a number is not finite or the file cannot be written
     */
    public static <T> void write(Path path, Class<T> type, List<? extends T> records) throws DataStorageException {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(records, "records");
        List<AnnotatedFields.Column> columns = AnnotatedFields.of(type, FieldLookup.CACHED);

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
        writeFile(path, text.toString());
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

    private static void writeFile(Path path, String text) throws DataStorageException {
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, text, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new DataStorageException("Cannot write CSV file " + path, e);
        }
    }
}
