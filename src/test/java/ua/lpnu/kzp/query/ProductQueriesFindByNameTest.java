package ua.lpnu.kzp.query;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static ua.lpnu.kzp.query.QueryFixtures.KETTLE_FIRST;
import static ua.lpnu.kzp.query.QueryFixtures.MOUSE_M;

/**
 * Tests for {@link ProductQueries#findByName} (#67).
 */
class ProductQueriesFindByNameTest {

    @Test
    void existingNameIsFound() {
        assertEquals(Optional.of(MOUSE_M), ProductQueries.findByName(QueryFixtures.products(), "Миша M"));
    }

    @Test
    void duplicateNameReturnsFirstInSourceOrder() {
        Optional<?> found = ProductQueries.findByName(QueryFixtures.products(), "Чайник T");

        assertSame(KETTLE_FIRST, found.orElseThrow());
    }

    @ParameterizedTest(name = "\"{0}\" is absent")
    @ValueSource(strings = {"Планшет", "чайник t", "Чайник", "Чайник T ", ""})
    void nonExactNameGivesEmpty(String name) {
        assertEquals(Optional.empty(), ProductQueries.findByName(QueryFixtures.products(), name));
    }

    @Test
    void emptyInputGivesEmpty() {
        assertEquals(Optional.empty(), ProductQueries.findByName(List.of(), "Миша M"));
    }

    @Test
    void nullNameIsRejectedWithMessage() {
        NullPointerException e = assertThrows(NullPointerException.class,
                () -> ProductQueries.findByName(QueryFixtures.products(), null));
        assertEquals("name must not be null", e.getMessage());
    }

    @Test
    void nullInputIsRejected() {
        assertThrows(NullPointerException.class, () -> ProductQueries.findByName(null, "Миша M"));
    }
}
