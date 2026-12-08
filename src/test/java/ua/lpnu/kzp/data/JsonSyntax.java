package ua.lpnu.kzp.data;

/**
 * Test-only strict JSON syntax checker (recursive descent over RFC 8259 grammar).
 *
 * <p>Accepts arrays, objects, strings with escapes, numbers, {@code true}, {@code false} and
 * {@code null}; rejects trailing commas, unescaped control characters, bad escapes and trailing text.</p>
 */
final class JsonSyntax {

    private static final String SIMPLE_ESCAPES = "\"\\/bfnrt";
    private static final String HEX = "0123456789abcdefABCDEF";

    private final String text;
    private int pos;

    private JsonSyntax(String text) {
        this.text = text;
    }

    /**
     * Checks that {@code text} is one JSON value, optionally surrounded by whitespace.
     *
     * @throws IllegalArgumentException with the position of the first error
     */
    static void check(String text) {
        arraySize(text);
    }

    /**
     * Checks {@code text} like {@link #check} and returns the number of elements of the top-level array.
     *
     * @return element count, or {@code -1} if the top-level value is not an array
     * @throws IllegalArgumentException with the position of the first error
     */
    static int arraySize(String text) {
        JsonSyntax parser = new JsonSyntax(text);
        parser.whitespace();
        int size = parser.value();
        parser.whitespace();
        if (parser.pos != text.length()) {
            throw parser.error("trailing text");
        }
        return size;
    }

    private int value() {
        char c = peek();
        if (c == '[') {
            return array();
        }
        if (c == '{') {
            object();
        } else if (c == '"') {
            string();
        } else if (c == 't') {
            literal("true");
        } else if (c == 'f') {
            literal("false");
        } else if (c == 'n') {
            literal("null");
        } else if (c == '-' || isDigit(c)) {
            number();
        } else {
            throw error("unexpected character '" + c + "'");
        }
        return -1;
    }

    private int array() {
        expect('[');
        whitespace();
        if (peek() == ']') {
            pos++;
            return 0;
        }
        int size = 0;
        while (true) {
            whitespace();
            value();
            size++;
            whitespace();
            char c = next();
            if (c == ']') {
                return size;
            }
            if (c != ',') {
                throw error("expected ',' or ']'");
            }
        }
    }

    private void object() {
        expect('{');
        whitespace();
        if (peek() == '}') {
            pos++;
            return;
        }
        while (true) {
            whitespace();
            if (peek() != '"') {
                throw error("expected a key");
            }
            string();
            whitespace();
            expect(':');
            whitespace();
            value();
            whitespace();
            char c = next();
            if (c == '}') {
                return;
            }
            if (c != ',') {
                throw error("expected ',' or '}'");
            }
        }
    }

    private void string() {
        expect('"');
        while (true) {
            char c = next();
            if (c == '"') {
                return;
            }
            if (c < ' ') {
                throw error("unescaped control character");
            }
            if (c == '\\') {
                char escape = next();
                if (escape == 'u') {
                    for (int i = 0; i < 4; i++) {
                        if (HEX.indexOf(next()) < 0) {
                            throw error("bad hex digit");
                        }
                    }
                } else if (SIMPLE_ESCAPES.indexOf(escape) < 0) {
                    throw error("bad escape");
                }
            }
        }
    }

    private void number() {
        if (peek() == '-') {
            pos++;
        }
        if (peek() == '0') {
            pos++;
        } else {
            digits();
        }
        if (peek() == '.') {
            pos++;
            digits();
        }
        if (peek() == 'e' || peek() == 'E') {
            pos++;
            if (peek() == '+' || peek() == '-') {
                pos++;
            }
            digits();
        }
    }

    private void digits() {
        if (!isDigit(peek())) {
            throw error("expected a digit");
        }
        while (isDigit(peek())) {
            pos++;
        }
    }

    private void literal(String word) {
        if (!text.startsWith(word, pos)) {
            throw error("expected " + word);
        }
        pos += word.length();
    }

    private void whitespace() {
        while (pos < text.length() && " \t\n\r".indexOf(text.charAt(pos)) >= 0) {
            pos++;
        }
    }

    private void expect(char c) {
        if (next() != c) {
            throw error("expected '" + c + "'");
        }
    }

    /** Returns the current character, or NUL at the end (never valid where a value is expected). */
    private char peek() {
        return pos < text.length() ? text.charAt(pos) : '\0';
    }

    private char next() {
        if (pos >= text.length()) {
            throw error("unexpected end");
        }
        return text.charAt(pos++);
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message + " at " + pos);
    }
}
