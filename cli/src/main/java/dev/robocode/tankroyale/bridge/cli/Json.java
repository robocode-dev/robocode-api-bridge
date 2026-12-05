package dev.robocode.tankroyale.bridge.cli;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Writes the machine interface's JSON documents: objects, arrays, strings, numbers, booleans and null. */
final class Json {
    /** The machine interface's format; fields may be added within a format but never removed or redefined. */
    static final int FORMAT = 1;

    private Json() { }

    static String write(Object value) {
        StringBuilder text = new StringBuilder();
        write(value, text);
        return text.toString();
    }

    private static void write(Object value, StringBuilder text) {
        if (value == null) {
            text.append("null");
        } else if (value instanceof Map) {
            text.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                if (!first) text.append(',');
                first = false;
                string(String.valueOf(entry.getKey()), text);
                text.append(':');
                write(entry.getValue(), text);
            }
            text.append('}');
        } else if (value instanceof List) {
            text.append('[');
            boolean first = true;
            for (Object item : (List<?>) value) {
                if (!first) text.append(',');
                first = false;
                write(item, text);
            }
            text.append(']');
        } else if (value instanceof Boolean || value instanceof Integer || value instanceof Long) {
            text.append(value);
        } else {
            string(value instanceof Path ? value.toString() : String.valueOf(value), text);
        }
    }

    private static void string(String value, StringBuilder text) {
        text.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"': text.append("\\\""); break;
                case '\\': text.append("\\\\"); break;
                case '\n': text.append("\\n"); break;
                case '\r': text.append("\\r"); break;
                case '\t': text.append("\\t"); break;
                default:
                    // Every character outside printable ASCII is escaped, so the document is the same bytes
                    // whatever the console's encoding and a program reading it as UTF-8 gets the exact paths.
                    if (c < 0x20 || c > 0x7e) text.append(String.format("\\u%04x", (int) c));
                    else text.append(c);
            }
        }
        text.append('"');
    }
}
