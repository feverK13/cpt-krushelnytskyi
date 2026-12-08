package ua.lpnu.kzp.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for the test-only {@link JsonSyntax} checker.
 */
class JsonSyntaxTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "[]",
        "{}",
        " [ ] \n",
        "\"Привіт\"",
        "0",
        "-0.5",
        "30000.0",
        "1e10",
        "2.5E-3",
        "true",
        "false",
        "null",
        "[1, -2.5, 3e+2, true, false, null, \"x\"]",
        "{\"a\": [1, {\"b\": null}], \"c\": \"d\"}",
        "\"q\\\" b\\\\ s\\/ \\b\\f\\n\\r\\t \\u00e9\\u001F\"",
        "[\r\n  {\"k\": 1},\r\n  {\"k\": 2}\r\n]\r\n"
    })
    void acceptsValidJson(String text) {
        assertDoesNotThrow(() -> JsonSyntax.check(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "   ",
        "[1,]",
        "{\"a\": 1,}",
        "[1 2]",
        "{\"a\" 1}",
        "{a: 1}",
        "{\"a\": 1",
        "[1",
        "\"abc",
        "\"a\u0001b\"",
        "\"tab\there\"",
        "\"\\x\"",
        "\"\\u12\"",
        "\"\\u12g4\"",
        "01",
        "1.",
        ".5",
        "-",
        "1e",
        "+1",
        "tru",
        "nul",
        "[1]]",
        "{} {}",
        "'single'"
    })
    void rejectsInvalidJson(String text) {
        assertThrows(IllegalArgumentException.class, () -> JsonSyntax.check(text));
    }

    @Test
    void countsTopLevelArrayElements() {
        assertEquals(0, JsonSyntax.arraySize("[]"));
        assertEquals(3, JsonSyntax.arraySize("[1, [2, 3], {\"a\": [4]}]"));
        assertEquals(-1, JsonSyntax.arraySize("{\"a\": [1, 2]}"));
    }
}
