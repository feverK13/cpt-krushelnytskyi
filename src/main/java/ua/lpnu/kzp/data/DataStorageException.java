package ua.lpnu.kzp.data;

import java.io.Serial;

/**
 * Checked exception for a failure to store or load data; the original error is kept as the cause.
 */
public final class DataStorageException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Creates an exception with a message and no cause. */
    public DataStorageException(String message) {
        super(message);
    }

    /** Creates an exception with a message and the error that caused it. */
    public DataStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
