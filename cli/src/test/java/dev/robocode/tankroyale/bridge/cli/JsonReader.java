package dev.robocode.tankroyale.bridge.cli;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A strict JSON reader for tests: a document that is not exactly one JSON value fails. */
final class JsonReader {
    private final String text;
    private int index;

    private JsonReader(String text) {
        this.text = text;
    }

    static Object read(String text) {
        JsonReader reader = new JsonReader(text);
        reader.space();
        Object value = reader.value();
        reader.space();
        if (reader.index != text.length()) throw new IllegalArgumentException("Text after the JSON document at " + reader.index);
        return value;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> object(Object value) {
        if (!(value instanceof Map)) throw new IllegalArgumentException("Not a JSON object: " + value);
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    static List<Object> array(Object value) {
        if (!(value instanceof List)) throw new IllegalArgumentException("Not a JSON array: " + value);
        return (List<Object>) value;
    }

    private Object value() {
        if (index >= text.length()) throw new IllegalArgumentException("Unexpected end of JSON");
        char c = text.charAt(index);
        if (c == '{') {
            index++;
            Map<String, Object> map = new LinkedHashMap<>();
            space();
            if (peek('}')) return map;
            do {
                space();
                String key = string();
                space();
                expect(':');
                space();
                map.put(key, value());
                space();
            } while (take(','));
            expect('}');
            return map;
        }
        if (c == '[') {
            index++;
            List<Object> list = new ArrayList<>();
            space();
            if (peek(']')) return list;
            do {
                space();
                list.add(value());
                space();
            } while (take(','));
            expect(']');
            return list;
        }
        if (c == '"') return string();
        if (text.startsWith("true", index)) { index += 4; return Boolean.TRUE; }
        if (text.startsWith("false", index)) { index += 5; return Boolean.FALSE; }
        if (text.startsWith("null", index)) { index += 4; return null; }
        int start = index;
        while (index < text.length() && "-0123456789".indexOf(text.charAt(index)) >= 0) index++;
        if (start == index) throw new IllegalArgumentException("Unexpected character at " + index);
        return Long.parseLong(text.substring(start, index));
    }

    private String string() {
        expect('"');
        StringBuilder value = new StringBuilder();
        while (true) {
            char c = text.charAt(index++);
            if (c == '"') return value.toString();
            if (c == '\\') {
                char e = text.charAt(index++);
                switch (e) {
                    case 'n': value.append('\n'); break;
                    case 'r': value.append('\r'); break;
                    case 't': value.append('\t'); break;
                    case 'b': value.append('\b'); break;
                    case 'f': value.append('\f'); break;
                    case 'u': value.append((char) Integer.parseInt(text.substring(index, index + 4), 16)); index += 4; break;
                    default: value.append(e);
                }
            } else if (c < 0x20) {
                throw new IllegalArgumentException("Unescaped control character in a JSON string at " + (index - 1));
            } else {
                value.append(c);
            }
        }
    }

    private void space() {
        while (index < text.length() && Character.isWhitespace(text.charAt(index))) index++;
    }

    private boolean peek(char c) {
        if (index < text.length() && text.charAt(index) == c) { index++; return true; }
        return false;
    }

    private boolean take(char c) {
        return peek(c);
    }

    private void expect(char c) {
        if (index >= text.length() || text.charAt(index) != c) throw new IllegalArgumentException("Expected " + c + " at " + index);
        index++;
    }
}
