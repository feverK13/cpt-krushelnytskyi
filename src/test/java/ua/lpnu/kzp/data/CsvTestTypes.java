package ua.lpnu.kzp.data;

/**
 * Test-only record types for the exporter tests; none of them is a product.
 */
final class CsvTestTypes {

    private CsvTestTypes() {
    }

    /** Annotated fields declared out of alphabetical order, plus fields that must not be exported. */
    static final class Flat {
        static String ignoredStatic = "static";

        @CsvColumn("Zeta")
        private final String zeta;
        private final String notExported;
        @CsvColumn("Alpha")
        private final String alpha;
        @CsvColumn("Count")
        private final int count;

        Flat(String zeta, String alpha, int count) {
            this.zeta = zeta;
            this.notExported = "hidden";
            this.alpha = alpha;
            this.count = count;
        }
    }

    /** Base class with a private annotated field. */
    static class Base {
        @CsvColumn("base")
        private final String base;

        Base(String base) {
            this.base = base;
        }
    }

    /** Subclass adding its own annotated field; its column sorts before the inherited one. */
    static final class Sub extends Base {
        @CsvColumn("own")
        private final String alsoOwn;

        Sub(String base, String alsoOwn) {
            super(base);
            this.alsoOwn = alsoOwn;
        }
    }

    /** A class without any annotated field. */
    static final class NoColumns {
        private final String value = "x";
    }

    /** Numbers and a nullable field, to check the number format. */
    static final class Numbers {
        @CsvColumn("double")
        private final double amount;
        @CsvColumn("float")
        private final Float ratio;
        @CsvColumn("text")
        private final String text;

        Numbers(double amount, Float ratio, String text) {
            this.amount = amount;
            this.ratio = ratio;
            this.text = text;
        }
    }

    /** A header that itself needs quoting. */
    static final class OddHeader {
        @CsvColumn("ціна, грн")
        private final String price;

        OddHeader(String price) {
            this.price = price;
        }
    }

    /** A header with a quote and a backslash, to check key escaping. */
    static final class QuotedHeader {
        @CsvColumn("say \"hi\" \\ end")
        private final String text;

        QuotedHeader(String text) {
            this.text = text;
        }
    }

    /** A {@code Boolean}, a nullable string and a value that is neither number nor string. */
    static final class Flags {
        @CsvColumn("active")
        private final Boolean active;
        @CsvColumn("letter")
        private final char letter;
        @CsvColumn("note")
        private final String note;

        Flags(Boolean active, char letter, String note) {
            this.active = active;
            this.letter = letter;
            this.note = note;
        }
    }
}
