package ua.lpnu.kzp.model;

import ua.lpnu.kzp.data.CsvColumn;
import ua.lpnu.kzp.data.CsvParser;
import ua.lpnu.kzp.data.DataStorageException;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An immutable, always valid item of the electronics store.
 *
 * <p>Instances come from {@link #of}, {@link #fromCsv} or {@link #builder()}, which pick the
 * subtype from the category via {@link ProductKind}.</p>
 *
 * <p>The class is sealed: the only subtypes are {@link Laptop}, {@link Peripheral} and
 * {@link OtherProduct}, so a {@code switch} over them can be checked for exhaustiveness by the
 * compiler. {@code OtherProduct} is the fallback for every category that is neither a laptop nor
 * a peripheral, so any valid CSV line still yields a product.</p>
 *
 * <p>Price must be {@code > 0}: this is a compliant refinement of the Lab 2 minimum rule, because
 * Lab 1 rejected a price of 0.</p>
 */
public abstract sealed class Product permits Laptop, Peripheral, OtherProduct {

    private static final int FIELD_COUNT = 5;
    private static final String SEPARATOR = ";";
    private static final Pattern DECIMAL = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final Pattern INTEGER = Pattern.compile("-?\\d+");
    private static final BigInteger MAX_INT = BigInteger.valueOf(Integer.MAX_VALUE);
    private static final BigInteger MIN_INT = BigInteger.valueOf(Integer.MIN_VALUE);

    // Column positions of the export format (Java field names sorted, see CsvExporter).
    private static final int EXPORT_CATEGORY = 0;
    private static final int EXPORT_NAME = 1;
    private static final int EXPORT_PRICE = 2;
    private static final int EXPORT_STOCK = 3;
    private static final int EXPORT_WARRANTY_MONTHS = 4;

    private final ProductKind kind;
    @CsvColumn("назва")
    private final String name;
    @CsvColumn("категорія")
    private final String category;
    @CsvColumn("ціна")
    private final double price;
    @CsvColumn("гарантія")
    private final int warrantyMonths;
    @CsvColumn("залишок")
    private final int stock;

    /**
     * Validates and stores the fields; name and category are stripped.
     *
     * <p>Non-finite prices are rejected here for direct callers, while {@link #fromCsv} reports a
     * price that overflows {@code double} as {@link ValidationError#TOO_LARGE}. After the field
     * checks the category must belong to {@code kind}, which only a direct subtype constructor
     * can violate.</p>
     *
     * @throws NullPointerException       if {@code name} or {@code category} is {@code null}
     * @throws ProductValidationException for the first failing field, checked in the order of the
     *                                    parameters (the Lab 1 order)
     */
    protected Product(
            ProductKind kind, String name, String category, double price, int warrantyMonths, int stock) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.name = checkName(name);
        this.category = checkCategory(category);
        checkPrice(price);
        this.price = price;
        WarrantyStock.checkWarrantyMonths(warrantyMonths);
        this.warrantyMonths = warrantyMonths;
        WarrantyStock.checkStock(stock);
        this.stock = stock;
        checkKind(kind, this.category);
    }

    /**
     * Blocks finalizer attacks on a partially constructed product; the constructor can throw
     * (SpotBugs {@code CT_CONSTRUCTOR_THROW}) and the class cannot be final.
     */
    @Override
    @SuppressWarnings({"removal", "deprecation"})
    protected final void finalize() {
        // intentionally empty
    }

    // A static helper keeps the throw out of the constructor body (SpotBugs CT_CONSTRUCTOR_THROW).
    private static void checkKind(ProductKind kind, String category) {
        if (!kind.accepts(category)) {
            throw new ProductValidationException(
                    RecordField.CATEGORY, ValidationError.CATEGORY_MISMATCH, category);
        }
    }

    /**
     * Creates the subtype that matches the category.
     *
     * @throws NullPointerException       if {@code name} or {@code category} is {@code null}
     * @throws ProductValidationException for the first failing field, in parameter order
     */
    public static Product of(String name, String category, double price, int warrantyMonths, int stock) {
        return ProductKind.fromCategory(category).create(name, category, price, warrantyMonths, stock);
    }

    /**
     * Returns a new builder.
     *
     * @return an empty {@link Builder}
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Parses one CSV line {@code name;category;price;warrantyMonths;stock}; fields are trimmed.
     *
     * <p>Numbers are plain decimals ({@code -?\d+(\.\d+)?}); warranty and stock must fit into
     * {@code int}. Each field is parsed and checked before the next one, so the first failing
     * field wins.</p>
     *
     * @throws NullPointerException       if {@code line} is {@code null}
     * @throws ProductValidationException for a blank line, a wrong field count or the first
     *                                    invalid field; its {@link ProductValidationException#detail()
     *                                    detail} is the raw field text, so the Lab 1 message can be
     *                                    rendered from {@code field()}, {@code error()} and
     *                                    {@code detail()}
     */
    public static Product fromCsv(String line) {
        Objects.requireNonNull(line, "line");
        if (line.isBlank()) {
            throw new ProductValidationException(null, ValidationError.EMPTY_LINE, null);
        }
        String[] fields = line.split(SEPARATOR, -1);
        if (fields.length != FIELD_COUNT) {
            throw new ProductValidationException(
                    null, ValidationError.FIELD_COUNT, String.valueOf(fields.length));
        }
        String name = checkName(fields[RecordField.NAME.index()]);
        String category = checkCategory(fields[RecordField.CATEGORY.index()]);
        double price = parsePrice(fields[RecordField.PRICE.index()].strip());
        int warrantyMonths = parseInt(
                RecordField.WARRANTY_MONTHS, fields[RecordField.WARRANTY_MONTHS.index()].strip());
        int stock = parseInt(RecordField.STOCK, fields[RecordField.STOCK.index()].strip());
        return of(name, category, price, warrantyMonths, stock);
    }

    /**
     * Creates a product from the fields of one exported CSV record, in export column order:
     * category, name, price, stock, warrantyMonths.
     *
     * <p>Fields are checked with the same rules and in the same order as {@link #fromCsv} (name,
     * category, price, warrantyMonths, stock).</p>
     *
     * @throws NullPointerException if {@code fields} or one of its elements is {@code null}
     * @throws DataStorageException for a wrong field count (no cause) or an invalid field (the cause is the
     *                              {@link ProductValidationException})
     */
    public static Product fromFields(List<String> fields) throws DataStorageException {
        Objects.requireNonNull(fields, "fields");
        if (fields.size() != FIELD_COUNT) {
            throw new DataStorageException(
                    "Expected " + FIELD_COUNT + " fields in an exported record, got " + fields.size());
        }
        try {
            String name = checkName(fields.get(EXPORT_NAME));
            String category = checkCategory(fields.get(EXPORT_CATEGORY));
            double price = parsePrice(fields.get(EXPORT_PRICE).strip());
            int warrantyMonths = parseInt(
                    RecordField.WARRANTY_MONTHS, fields.get(EXPORT_WARRANTY_MONTHS).strip());
            int stock = parseInt(RecordField.STOCK, fields.get(EXPORT_STOCK).strip());
            return of(name, category, price, warrantyMonths, stock);
        } catch (ProductValidationException e) {
            throw new DataStorageException("Invalid exported record: " + e.getMessage(), e);
        }
    }

    /**
     * Parses one record of the export format ({@link CsvParser}) and creates the product with
     * {@link #fromFields}.
     *
     * @throws DataStorageException if the text is not exactly one well-formed record or a field is invalid
     */
    public static Product fromExportedCsv(String line) throws DataStorageException {
        return fromFields(CsvParser.parse(line));
    }

    private static double parsePrice(String raw) {
        requirePresent(RecordField.PRICE, raw);
        if (!DECIMAL.matcher(raw).matches()) {
            throw new ProductValidationException(RecordField.PRICE, ValidationError.NOT_A_NUMBER, raw);
        }
        double price = Double.parseDouble(raw);
        if (Double.isInfinite(price)) {
            throw new ProductValidationException(RecordField.PRICE, ValidationError.TOO_LARGE, raw);
        }
        try {
            checkPrice(price);
        } catch (ProductValidationException e) {
            throw withRawDetail(e, raw);
        }
        return price;
    }

    private static int parseInt(RecordField field, String raw) {
        requirePresent(field, raw);
        if (!INTEGER.matcher(raw).matches()) {
            throw new ProductValidationException(
                    field,
                    DECIMAL.matcher(raw).matches() ? ValidationError.NOT_AN_INTEGER : ValidationError.NOT_A_NUMBER,
                    raw);
        }
        BigInteger parsed = new BigInteger(raw);
        if (parsed.compareTo(MAX_INT) > 0) {
            throw new ProductValidationException(field, ValidationError.TOO_LARGE, raw);
        }
        // Below Integer.MIN_VALUE the value is clamped so the field check still reports NEGATIVE.
        int value = parsed.max(MIN_INT).intValue();
        try {
            if (field == RecordField.WARRANTY_MONTHS) {
                WarrantyStock.checkWarrantyMonths(value);
            } else {
                WarrantyStock.checkStock(value);
            }
        } catch (ProductValidationException e) {
            throw withRawDetail(e, raw);
        }
        return value;
    }

    private static void requirePresent(RecordField field, String raw) {
        if (raw.isEmpty()) {
            throw new ProductValidationException(field, ValidationError.EMPTY_FIELD, null);
        }
    }

    // Lab 1 quotes the field as written ("0.00", "-03"), not in canonical form.
    private static ProductValidationException withRawDetail(ProductValidationException e, String raw) {
        return new ProductValidationException(e.field(), e.error(), raw);
    }

    // null is a programming error, not bad input, so it is not a ProductValidationException.
    static String checkName(String name) {
        return checkText(RecordField.NAME, Objects.requireNonNull(name, "name"));
    }

    static String checkCategory(String category) {
        return checkText(RecordField.CATEGORY, Objects.requireNonNull(category, "category"));
    }

    private static String checkText(RecordField field, String value) {
        String stripped = value.strip();
        if (stripped.isEmpty()) {
            throw new ProductValidationException(field, ValidationError.EMPTY_FIELD, null);
        }
        return stripped;
    }

    // -0.0 is not less than 0, so it is reported as NOT_POSITIVE, like "-0" in Lab 1.
    static void checkPrice(double price) {
        if (Double.isNaN(price)) {
            throw new ProductValidationException(
                    RecordField.PRICE, ValidationError.NOT_A_NUMBER, Double.toString(price));
        }
        if (Double.isInfinite(price)) {
            throw new ProductValidationException(
                    RecordField.PRICE, ValidationError.TOO_LARGE, Double.toString(price));
        }
        if (price < 0) {
            throw new ProductValidationException(
                    RecordField.PRICE, ValidationError.NEGATIVE, canonical(price));
        }
        if (price <= 0) {
            throw new ProductValidationException(
                    RecordField.PRICE, ValidationError.NOT_POSITIVE, canonical(price));
        }
    }

    private static String canonical(double price) {
        return BigDecimal.valueOf(price).toPlainString();
    }

    /** Returns the kind of this product. */
    public final ProductKind kind() {
        return kind;
    }

    /** Returns the stripped, non-blank name. */
    public String getName() {
        return name;
    }

    /** Returns the stripped, non-blank category. */
    public String getCategory() {
        return category;
    }

    /** Returns the price in UAH. */
    public double getPrice() {
        return price;
    }

    /** Returns the warranty length in months. */
    public int getWarrantyMonths() {
        return warrantyMonths;
    }

    /** Returns the number of items in stock. */
    public int getStock() {
        return stock;
    }

    /** Returns the warranty and the stock as one immutable value. */
    public WarrantyStock warrantyStock() {
        return new WarrantyStock(warrantyMonths, stock);
    }

    /**
     * Returns the cost of the warranty in UAH, rounded to two decimals.
     *
     * <p>The value is never negative and is 0 when {@link #getWarrantyMonths()} is 0. The rule
     * depends on the subtype.</p>
     */
    public abstract double warrantyCost();

    /** Rounds a UAH amount to two decimals; shared by the {@link #warrantyCost()} overrides. */
    static double roundMoney(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }

    /**
     * Compares two products for equality.
     *
     * <p>Two products are equal if and only if they have exactly the same class and all five
     * fields are equal: name, category, price (by {@link Double#compare}), warrantyMonths and
     * stock. Products of different subtypes are never equal, even with identical fields. The
     * relation is reflexive, symmetric, transitive and consistent, and {@code null} is never
     * equal; all fields are immutable.</p>
     */
    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Product other = (Product) o;
        return Objects.equals(name, other.name)
                && Objects.equals(category, other.category)
                && Double.compare(price, other.price) == 0
                && warrantyMonths == other.warrantyMonths
                && stock == other.stock;
    }

    /** Hashes the same five fields as {@link #equals}; the class is not mixed in. */
    @Override
    public final int hashCode() {
        return Objects.hash(name, category, Double.hashCode(price), warrantyMonths, stock);
    }

    /** Renders the product for diagnostics, with a locale-independent two-decimal price. */
    @Override
    public String toString() {
        return String.format(
                Locale.ROOT,
                "Product[name=%s, category=%s, price=%.2f, warrantyMonths=%d, stock=%d]",
                name,
                category,
                price,
                warrantyMonths,
                stock);
    }

    /**
     * Collects field values and creates a {@link Product} through {@link Product#of}, so the
     * builder cannot produce an invalid product. Unset text is {@code null}, unset numbers
     * are 0.
     */
    public static final class Builder {

        private String name;
        private String category;
        private double price;
        private int warrantyMonths;
        private int stock;

        private Builder() {
        }

        /** Sets the name. */
        public Builder name(String name) {
            this.name = name;
            return this;
        }

        /** Sets the category. */
        public Builder category(String category) {
            this.category = category;
            return this;
        }

        /** Sets the price in UAH. */
        public Builder price(double price) {
            this.price = price;
            return this;
        }

        /** Sets the warranty length in months. */
        public Builder warrantyMonths(int warrantyMonths) {
            this.warrantyMonths = warrantyMonths;
            return this;
        }

        /** Sets the number of items in stock. */
        public Builder stock(int stock) {
            this.stock = stock;
            return this;
        }

        /**
         * Creates a new product from the current values.
         *
         * @throws NullPointerException       if the name or the category is not set
         * @throws ProductValidationException as {@link Product#of} does
         */
        public Product build() {
            return of(name, category, price, warrantyMonths, stock);
        }
    }
}
