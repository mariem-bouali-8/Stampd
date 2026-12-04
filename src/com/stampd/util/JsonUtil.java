package com.stampd.util;

import java.util.HashMap;
import java.util.Map;

/**
 * Utilitaire léger de sérialisation/désérialisation JSON en Java pur
 * (sans aucune librairie externe comme Jackson ou Gson).
 */
public final class JsonUtil {

    private JsonUtil() {
    }

    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    public static String quote(String value) {
        return value == null ? "null" : "\"" + escape(value) + "\"";
    }

    /**
     * Parse un objet JSON plat {"cle":"valeur","nombre":12} en Map<String, String>.
     */
    public static Map<String, String> parseFlatObject(String json) {
        Map<String, String> result = new HashMap<>();
        if (json == null) {
            return result;
        }
        String s = json.trim();
        if (!s.startsWith("{") || !s.endsWith("}")) {
            return result;
        }
        int i = 1;
        int n = s.length() - 1;
        while (i < n) {
            while (i < n && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ',')) {
                i++;
            }
            if (i >= n) {
                break;
            }
            if (s.charAt(i) != '"') {
                break;
            }
            int[] keyEnd = new int[1];
            String key = readQuotedString(s, i, keyEnd);
            i = keyEnd[0];

            while (i < n && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ':')) {
                i++;
            }
            if (i >= n) {
                break;
            }

            if (s.charAt(i) == '"') {
                int[] valEnd = new int[1];
                String val = readQuotedString(s, i, valEnd);
                result.put(key, val);
                i = valEnd[0];
            } else {
                int start = i;
                while (i < n && s.charAt(i) != ',' && s.charAt(i) != '}') {
                    i++;
                }
                String raw = s.substring(start, i).trim();
                if (!"null".equals(raw)) {
                    result.put(key, raw);
                }
            }
        }
        return result;
    }

    private static String readQuotedString(String s, int startQuote, int[] outNextIndex) {
        StringBuilder sb = new StringBuilder();
        int i = startQuote + 1;
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') {
                break;
            }
            if (c == '\\' && i < s.length()) {
                char esc = s.charAt(i++);
                switch (esc) {
                    case '"', '\\', '/' -> sb.append(esc);
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    default -> sb.append(esc);
                }
            } else {
                sb.append(c);
            }
        }
        outNextIndex[0] = i;
        return sb.toString();
    }
}
