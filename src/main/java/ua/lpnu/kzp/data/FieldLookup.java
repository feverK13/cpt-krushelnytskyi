package ua.lpnu.kzp.data;

/**
 * How an exporter finds the {@link CsvColumn} fields of its type.
 *
 * <p>Both modes give the same columns in the same order; they differ only in how often the
 * reflection runs.</p>
 */
public enum FieldLookup {

    /** Resolve the fields of a class once and reuse them for every later export of that class. */
    CACHED,

    /** Resolve the fields through reflection again on every render call. */
    UNCACHED
}
