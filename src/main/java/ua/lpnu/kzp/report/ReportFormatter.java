package ua.lpnu.kzp.report;

import ua.lpnu.kzp.metrics.Metrics;
import ua.lpnu.kzp.metrics.WarrantyCostSummary;
import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductDescriber;
import ua.lpnu.kzp.model.ProductKind;
import ua.lpnu.kzp.query.ProductQueries;

import java.nio.file.Path;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Builds the Ukrainian report text shown on the console and written to the output file.
 */
public final class ReportFormatter {

    private static final String ROW = "%-34s %16s%n";
    private static final int TABLE_WIDTH = 51;
    private static final String NO_RECORDS = "Немає коректних записів.";

    private ReportFormatter() {
    }

    /**
     * Builds the whole report text.
     *
     * <p>The report holds a title, the input path, a fixed-width table with the four metrics (or
     * a "no valid records" message instead), the number of skipped lines and, if there are any,
     * the skipped-line messages in file order. Numbers use {@link Locale#ROOT} and two decimals;
     * lines end with the platform line separator.</p>
     *
     * @param input           path of the processed input file
     * @param metrics         computed metrics, or empty if there were no valid records
     * @param skippedMessages Ukrainian skipped-line messages, in file order
     * @return the report text, ending with a line separator
     */
    public static String format(Path input, Optional<Metrics> metrics, List<String> skippedMessages) {
        StringBuilder report = new StringBuilder();
        report.append(String.format(Locale.ROOT, "Звіт: електронний магазин%n"));
        report.append(String.format(Locale.ROOT, "Вхідний файл: %s%n%n", input));

        if (metrics.isPresent()) {
            Metrics m = metrics.get();
            report.append(String.format(Locale.ROOT, ROW, "Показник", "Значення"));
            report.append(String.format(Locale.ROOT, "%s%n", "-".repeat(TABLE_WIDTH)));
            report.append(String.format(
                    Locale.ROOT, ROW, "Кількість коректних записів", String.valueOf(m.validCount())));
            report.append(String.format(
                    Locale.ROOT, ROW, "Середня ціна",
                    String.format(Locale.ROOT, "%.2f грн", m.averagePrice())));
            report.append(String.format(
                    Locale.ROOT, ROW, "Найдовша гарантія, міс.",
                    String.valueOf(m.longestWarrantyMonths())));
            report.append(String.format(
                    Locale.ROOT, ROW, "Загальний запас, шт.", String.valueOf(m.totalStock())));
        } else {
            report.append(String.format(Locale.ROOT, "Немає жодного коректного запису.%n"));
        }

        report.append(String.format(Locale.ROOT, "%nПропущено рядків: %d%n", skippedMessages.size()));
        if (!skippedMessages.isEmpty()) {
            report.append(String.format(Locale.ROOT, "%nПропущені рядки:%n"));
            for (String message : skippedMessages) {
                report.append(String.format(Locale.ROOT, "%s%n", message));
            }
        }
        return report.toString();
    }

    /**
     * Builds the report of {@link #format(Path, Optional, List)} followed by the warranty cost
     * section.
     *
     * <p>The section starts with a blank line and the title {@code Гарантійна вартість:}. Each
     * group has a row with the kind label, the count and the subtotal, then its policy text from
     * {@link ProductDescriber}; a total row closes the section. Without groups the section says
     * that there is nothing to calculate.</p>
     *
     * @param input           path of the processed input file
     * @param metrics         computed metrics, or empty if there were no valid records
     * @param skippedMessages Ukrainian skipped-line messages, in file order
     * @param warrantyCost    warranty cost summary of the valid products
     * @return the report text, ending with a line separator
     */
    public static String format(
            Path input, Optional<Metrics> metrics, List<String> skippedMessages,
            WarrantyCostSummary warrantyCost) {
        return format(input, metrics, skippedMessages) + warrantyCostSection(warrantyCost);
    }

    /**
     * Builds the "Потокові запити:" section from the {@link ProductQueries} results.
     *
     * <p>The section starts with a blank line and lists the in-stock count and names, the
     * warehouse value per category, per kind and per kind and category, price statistics, the top
     * {@value ProductQueries#DEFAULT_TOP_N}
     * by price and, if a name is given, the search result. With no products every subsection
     * prints an explicit "no records" line instead of numbers, so the infinite min/max of empty
     * statistics are never shown.</p>
     *
     * @param products valid products, in input order
     * @param find     product name to search for, if any
     * @return the section text, ending with a line separator
     */
    public static String queriesSection(List<Product> products, Optional<String> find) {
        StringBuilder section = new StringBuilder();
        section.append(String.format(Locale.ROOT, "%nПотокові запити:%n"));

        List<String> available = ProductQueries.productNames(ProductQueries.availableProducts(products));
        section.append(String.format(Locale.ROOT, "Товарів у наявності (залишок > 0): %d%n", available.size()));
        section.append(String.format(Locale.ROOT, "Назви в наявності: %s%n",
                available.isEmpty() ? "немає" : String.join(", ", available)));

        section.append(String.format(Locale.ROOT, "Вартість складу за категорією:%n"));
        Map<String, Double> byCategory = ProductQueries.warehouseValueByCategory(products);
        if (byCategory.isEmpty()) {
            section.append(String.format(Locale.ROOT, "%s%n", NO_RECORDS));
        }
        section.append(byCategory.entrySet().stream()
                .map(e -> String.format(Locale.ROOT, ROW, e.getKey(), money(e.getValue())))
                .collect(Collectors.joining()));

        section.append(String.format(Locale.ROOT, "Вартість складу за видом:%n"));
        Map<ProductKind, Double> values = ProductQueries.warehouseValueByKind(products);
        if (values.isEmpty()) {
            section.append(String.format(Locale.ROOT, "%s%n", NO_RECORDS));
        }
        section.append(values.entrySet().stream()
                .map(e -> String.format(Locale.ROOT, ROW, e.getKey().label(), money(e.getValue())))
                .collect(Collectors.joining()));
        section.append(valueByKindAndCategory(ProductQueries.warehouseValueByKindAndCategory(products)));

        section.append(String.format(Locale.ROOT, "Статистика цін:%n"));
        DoubleSummaryStatistics stats = ProductQueries.priceStatistics(products);
        if (stats.getCount() == 0) {
            section.append(String.format(Locale.ROOT, "Немає коректних записів для статистики.%n"));
        } else {
            section.append(String.format(Locale.ROOT, ROW, "Кількість", String.valueOf(stats.getCount())));
            section.append(String.format(Locale.ROOT, ROW, "Мінімум", money(stats.getMin())));
            section.append(String.format(Locale.ROOT, ROW, "Максимум", money(stats.getMax())));
            section.append(String.format(Locale.ROOT, ROW, "Середня", money(stats.getAverage())));
            section.append(String.format(Locale.ROOT, ROW, "Сума", money(stats.getSum())));
        }

        section.append(String.format(Locale.ROOT, "Топ-%d за ціною:%n", ProductQueries.DEFAULT_TOP_N));
        List<Product> top = ProductQueries.topByPrice(products, ProductQueries.DEFAULT_TOP_N);
        if (top.isEmpty()) {
            section.append(String.format(Locale.ROOT, "%s%n", NO_RECORDS));
        }
        section.append(IntStream.range(0, top.size())
                .mapToObj(i -> String.format(Locale.ROOT, "%d. %s – %s%n",
                        i + 1, top.get(i).getName(), money(top.get(i).getPrice())))
                .collect(Collectors.joining()));

        find.ifPresent(name -> section.append(findLine(name, ProductQueries.findByName(products, name))));
        return section.toString();
    }

    private static String valueByKindAndCategory(Map<ProductKind, Map<String, Double>> values) {
        String heading = String.format(Locale.ROOT, "Вартість складу за видом і категорією:%n");
        if (values.isEmpty()) {
            return heading + String.format(Locale.ROOT, "%s%n", NO_RECORDS);
        }
        return heading + values.entrySet().stream()
                .map(kind -> String.format(Locale.ROOT, "%s:%n", kind.getKey().label())
                        + kind.getValue().entrySet().stream()
                                .map(category -> String.format(Locale.ROOT, ROW,
                                        "  " + category.getKey(), money(category.getValue())))
                                .collect(Collectors.joining()))
                .collect(Collectors.joining());
    }

    private static String findLine(String name, Optional<Product> found) {
        return found
                .map(p -> String.format(Locale.ROOT, "Пошук за назвою \"%s\": знайдено, ціна %s, залишок %d шт.%n",
                        name, money(p.getPrice()), p.getStock()))
                .orElseGet(() -> String.format(Locale.ROOT, "Пошук за назвою \"%s\": не знайдено%n", name));
    }

    private static String money(double value) {
        return String.format(Locale.ROOT, "%.2f грн", value);
    }

    private static String warrantyCostSection(WarrantyCostSummary summary) {
        StringBuilder section = new StringBuilder();
        section.append(String.format(Locale.ROOT, "%nГарантійна вартість:%n"));
        if (summary.groups().isEmpty()) {
            section.append(String.format(Locale.ROOT, "Немає коректних записів для розрахунку.%n"));
            return section.toString();
        }
        for (WarrantyCostSummary.Group group : summary.groups()) {
            section.append(String.format(
                    Locale.ROOT, ROW,
                    group.kind().label() + ", шт.: " + group.count(),
                    String.format(Locale.ROOT, "%.2f грн", group.subtotal())));
            section.append(String.format(
                    Locale.ROOT, "  %s%n", ProductDescriber.describe(group.representative())));
        }
        section.append(String.format(Locale.ROOT, "%s%n", "-".repeat(TABLE_WIDTH)));
        section.append(String.format(
                Locale.ROOT, ROW, "Разом", String.format(Locale.ROOT, "%.2f грн", summary.total())));
        return section.toString();
    }
}
