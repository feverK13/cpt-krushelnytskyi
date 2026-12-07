package ua.lpnu.kzp.data;

import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for the defensive copies in {@link InputProcessor.ProcessedInput} (#83).
 */
class ProcessedInputTest {

    private static final Product LAPTOP = Product.of("Ноутбук A", "Ноутбуки", 30000.00, 24, 2);
    private static final Product MOUSE = Product.of("Миша M", "Миші", 8000.00, 12, 5);

    private static InputProcessor.ProcessedInput withLaptop(Repository<Product> products) {
        products.add(LAPTOP);
        return new InputProcessor.ProcessedInput(products, List.of("Рядок 2: порожній рядок"));
    }

    @Test
    void laterChangesToTheSourceRepositoryAreNotVisible() {
        Repository<Product> source = new Repository<>();
        InputProcessor.ProcessedInput input = withLaptop(source);

        source.add(MOUSE);

        assertEquals(List.of(LAPTOP), input.products().all());
    }

    @Test
    void changesToTheReturnedRepositoryAreNotVisible() {
        InputProcessor.ProcessedInput input = withLaptop(new Repository<>());

        input.products().add(MOUSE);

        assertEquals(List.of(LAPTOP), input.products().all());
    }

    @Test
    void skippedMessagesRejectModificationAndIgnoreTheSourceList() {
        List<String> messages = new ArrayList<>(List.of("Рядок 2: порожній рядок"));
        InputProcessor.ProcessedInput input = new InputProcessor.ProcessedInput(new Repository<>(), messages);

        messages.add("Рядок 3: порожній рядок");

        assertEquals(List.of("Рядок 2: порожній рядок"), input.skippedMessages());
        assertThrows(UnsupportedOperationException.class, () -> input.skippedMessages().add("Рядок 4: порожній рядок"));
    }
}
