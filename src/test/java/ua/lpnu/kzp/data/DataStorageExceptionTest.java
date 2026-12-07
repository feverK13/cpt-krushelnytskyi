package ua.lpnu.kzp.data;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link DataStorageException} (#83).
 */
class DataStorageExceptionTest {

    @Test
    void messageOnlyHasNoCause() {
        DataStorageException e = new DataStorageException("cannot write out/products.csv");

        assertEquals("cannot write out/products.csv", e.getMessage());
        assertNull(e.getCause());
    }

    @Test
    void causeIsTheSameInstance() {
        IOException cause = new IOException("disk full");
        DataStorageException e = new DataStorageException("cannot write out/products.csv", cause);

        assertEquals("cannot write out/products.csv", e.getMessage());
        assertSame(cause, e.getCause());
    }

    @Test
    void isACheckedException() {
        assertTrue(Exception.class.isAssignableFrom(DataStorageException.class));
        assertFalse(RuntimeException.class.isAssignableFrom(DataStorageException.class));
    }
}
