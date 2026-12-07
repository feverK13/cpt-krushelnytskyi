package ua.lpnu.kzp.report;

import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ReportFormatter#queriesSection} (#70).
 */
class ReportFormatterQueriesTest {

    private static String section(List<Product> products, Optional<String> find) {
        return ReportFormatter.queriesSection(products, find).replace(System.lineSeparator(), "\n");
    }

    @Test
    void emptyInputPrintsExplicitLinesAndNoNumbers() {
        assertEquals("""

                Потокові запити:
                Товарів у наявності (залишок > 0): 0
                Назви в наявності: немає
                Вартість складу за категорією:
                Немає коректних записів.
                Вартість складу за видом:
                Немає коректних записів.
                Вартість складу за видом і категорією:
                Немає коректних записів.
                Статистика цін:
                Немає коректних записів для статистики.
                Топ-5 за ціною:
                Немає коректних записів.
                """, section(List.of(), Optional.empty()));
    }

    @Test
    void outOfStockOnlyHasNoNamesButStillHasStatistics() {
        String text = section(List.of(Product.of("Ноутбук", "Ноутбуки", 1000.00, 12, 0)), Optional.empty());

        assertTrue(text.contains("Товарів у наявності (залишок > 0): 0\nНазви в наявності: немає\n"));
        assertTrue(text.contains("1. Ноутбук – 1000.00 грн\n"));
        assertTrue(text.contains("Ноутбук                                    0.00 грн\n"));
    }

    @Test
    void numbersIgnoreTheDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("uk-UA"));
            String text = section(List.of(Product.of("Миша", "Миші", 1234.5, 12, 2)), Optional.empty());
            assertTrue(text.contains("1234.50 грн"));
            assertFalse(text.contains("1234,50"));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void findLineIsAbsentWithoutName() {
        assertFalse(section(List.of(Product.of("Миша", "Миші", 10.0, 12, 2)), Optional.empty()).contains("Пошук"));
    }

    @Test
    void absentNameIsReportedAsNotFound() {
        assertTrue(section(List.of(Product.of("Миша", "Миші", 10.0, 12, 2)), Optional.of("Планшет"))
                .endsWith("Пошук за назвою \"Планшет\": не знайдено\n"));
    }
}
