package ua.lpnu.kzp.model;

import ua.lpnu.kzp.data.DataStorageException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for {@link Product#fromFields} and {@link Product#fromExportedCsv} (#84). Fields are in
 * export column order: category, name, price, stock, warrantyMonths.
 */
class ProductFromFieldsTest {

    private static DataStorageException rejected(List<String> fields) {
        return assertThrows(DataStorageException.class, () -> Product.fromFields(fields));
    }

    private static ProductValidationException cause(List<String> fields) {
        return assertInstanceOf(ProductValidationException.class, rejected(fields).getCause());
    }

    @Test
    void validFieldsGiveAnEqualProductOfTheRightSubtype() throws DataStorageException {
        Product laptop = Product.fromFields(List.of("Ноутбуки", "Ноутбук A", "30000.0", "2", "24"));
        Product mouse = Product.fromFields(List.of("Миші", "Миша M", "8000", "5", "12"));
        Product kettle = Product.fromFields(List.of("Побутова техніка", "Чайник T", "1500.5", "8", "0"));

        assertEquals(Product.of("Ноутбук A", "Ноутбуки", 30000.00, 24, 2), laptop);
        assertInstanceOf(Laptop.class, laptop);
        assertEquals(Product.of("Миша M", "Миші", 8000.00, 12, 5), mouse);
        assertInstanceOf(Peripheral.class, mouse);
        assertEquals(Product.of("Чайник T", "Побутова техніка", 1500.50, 0, 8), kettle);
        assertInstanceOf(OtherProduct.class, kettle);
    }

    @Test
    void unknownCategoryGivesOtherProduct() throws DataStorageException {
        Product product = Product.fromFields(List.of("Дрони", "Дрон D", "12000.0", "1", "6"));

        assertInstanceOf(OtherProduct.class, product);
        assertEquals(ProductKind.OTHER, product.kind());
    }

    @Test
    void wrongFieldCountHasNoCause() {
        DataStorageException four = rejected(List.of("Миші", "Миша M", "8000", "5"));
        DataStorageException six = rejected(List.of("Миші", "Миша M", "8000", "5", "12", "x"));

        assertEquals("Expected 5 fields in an exported record, got 4", four.getMessage());
        assertEquals("Expected 5 fields in an exported record, got 6", six.getMessage());
        assertNull(four.getCause());
        assertNull(six.getCause());
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of(List.of("Миші", "  ", "8000", "5", "12"), RecordField.NAME, ValidationError.EMPTY_FIELD),
                Arguments.of(List.of("", "Миша M", "8000", "5", "12"), RecordField.CATEGORY,
                        ValidationError.EMPTY_FIELD),
                Arguments.of(List.of("Миші", "Миша M", "abc", "5", "12"), RecordField.PRICE,
                        ValidationError.NOT_A_NUMBER),
                Arguments.of(List.of("Миші", "Миша M", "0", "5", "12"), RecordField.PRICE,
                        ValidationError.NOT_POSITIVE),
                Arguments.of(List.of("Миші", "Миша M", "8000", "1.5", "12"), RecordField.STOCK,
                        ValidationError.NOT_AN_INTEGER),
                Arguments.of(List.of("Миші", "Миша M", "8000", "5", "-1"), RecordField.WARRANTY_MONTHS,
                        ValidationError.NEGATIVE),
                Arguments.of(List.of("Миші", "Миша M", "8000", "-3", "12"), RecordField.STOCK,
                        ValidationError.NEGATIVE));
    }

    @ParameterizedTest
    @MethodSource("invalidFields")
    void invalidFieldIsWrappedWithTheValidationCause(List<String> fields, RecordField field, ValidationError error) {
        ProductValidationException cause = cause(fields);

        assertEquals(field, cause.field());
        assertEquals(error, cause.error());
    }

    @Test
    void priceNotANumberKeepsTheRawTextInTheMessage() {
        DataStorageException e = rejected(List.of("Миші", "Миша M", "abc", "5", "12"));

        assertEquals("Invalid exported record: price: not a number: \"abc\"", e.getMessage());
        assertEquals(RecordField.PRICE, ((ProductValidationException) e.getCause()).field());
    }

    @Test
    void validationOrderEqualsFromCsv() {
        ProductValidationException csv = assertThrows(ProductValidationException.class,
                () -> Product.fromCsv(" ;Миші;abc;-1;-3"));
        ProductValidationException exported = cause(List.of("Миші", " ", "abc", "-3", "-1"));
        ProductValidationException csvPrice = assertThrows(ProductValidationException.class,
                () -> Product.fromCsv("Миша;Миші;abc;-1;-3"));
        ProductValidationException exportedPrice = cause(List.of("Миші", "Миша", "abc", "-3", "-1"));
        ProductValidationException csvWarranty = assertThrows(ProductValidationException.class,
                () -> Product.fromCsv("Миша;Миші;10;-1;-3"));
        ProductValidationException exportedWarranty = cause(List.of("Миші", "Миша", "10", "-3", "-1"));

        assertEquals(RecordField.NAME, csv.field());
        assertEquals(csv.field(), exported.field());
        assertEquals(RecordField.PRICE, csvPrice.field());
        assertEquals(csvPrice.field(), exportedPrice.field());
        assertEquals(RecordField.WARRANTY_MONTHS, csvWarranty.field());
        assertEquals(csvWarranty.field(), exportedWarranty.field());
    }

    @Test
    void nullIsRejectedLikeFromCsv() {
        assertThrows(NullPointerException.class, () -> Product.fromFields(null));
    }

    @Test
    void fromExportedCsvReadsOneRecord() throws DataStorageException {
        assertEquals(Product.of("Монітор \"27\", IPS", "Монітори", 8000.00, 36, 1),
                Product.fromExportedCsv("Монітори,\"Монітор \"\"27\"\", IPS\",8000.0,1,36"));
    }

    @Test
    void fromExportedCsvRejectsTwoRecordsAndAnUnclosedQuote() {
        assertThrows(DataStorageException.class,
                () -> Product.fromExportedCsv("Миші,Миша M,8000,5,12\nМиші,Миша N,8000,5,12"));
        assertThrows(DataStorageException.class, () -> Product.fromExportedCsv("Миші,\"Миша M,8000,5,12"));
    }
}
