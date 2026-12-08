package ua.lpnu.kzp.data;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Objects;

/**
 * Turns records into text in one format and writes that text to a file.
 *
 * @param <T> record type
 */
public interface Exporter<T> {

    /**
     * Renders the records as text, without any I/O.
     *
     * @param records records in output order
     * @return the complete document
     * @throws NullPointerException if {@code records} is null
     * @throws DataStorageException if a record cannot be rendered
     */
    String render(List<? extends T> records) throws DataStorageException;

    /**
     * Returns the format name used in error messages, for example {@code CSV}.
     *
     * @return short upper-case format name
     */
    default String formatName() {
        return "export";
    }

    /**
     * Renders the records and writes the text to {@code path} in UTF-8, creating parent directories
     * and replacing an existing file.
     *
     * @param path    target file
     * @param records records in output order
     * @throws NullPointerException if {@code path} or {@code records} is null
     * @throws DataStorageException if rendering fails or the file cannot be written; an I/O failure is the cause
     */
    default void export(Path path, List<? extends T> records) throws DataStorageException {
        Objects.requireNonNull(path, "path");
        String text = render(records);
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, text, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new DataStorageException("Cannot write " + formatName() + " file " + path, e);
        }
    }
}
