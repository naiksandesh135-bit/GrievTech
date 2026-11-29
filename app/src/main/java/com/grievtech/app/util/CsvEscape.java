package com.grievtech.app.util;

public class CsvEscape {

    public static String escapeCell(String value) {
        if (value == null) {
            return "";
        }

        String trimmed = value.trim();

        if (!trimmed.isEmpty()) {
            char first = trimmed.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                trimmed = "'" + trimmed;
            }
        }

        boolean containsSpecial = trimmed.contains(",") || trimmed.contains("\"") ||
                                  trimmed.contains("\n") || trimmed.contains("\r");

        if (containsSpecial) {
            trimmed = trimmed.replace("\"", "\"\"");
            return "\"" + trimmed + "\"";
        }

        return trimmed;
    }
}
