package ua.lpnu.kzp.data;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a field that {@link CsvExporter} writes as a CSV column and {@link JsonExporter} as an object key;
 * {@link #value()} is the header text and the key.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface CsvColumn {

    /** Returns the column header. */
    String value();
}
