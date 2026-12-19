package com.greenerp.analytics.report;

import java.util.Arrays;
import java.util.stream.Collectors;

public final class CsvWriter {

    public static final String SEPARATOR = ";";
    public static final String LINE_BREAK = "\r\n";

    private CsvWriter() {
    }

    public static String row(String... fields) {
        return Arrays.stream(fields).map(CsvWriter::escape).collect(Collectors.joining(SEPARATOR)) + LINE_BREAK;
    }

    // Une valeur texte qui commence par =, + ou @ serait interprétée comme une formule par un tableur :
    // elle est préfixée d'une apostrophe. Un tiret n'est neutralisé que s'il ne s'agit pas d'un nombre.
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        String safe = needsFormulaGuard(value) ? "'" + value : value;
        if (safe.contains(SEPARATOR) || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    private static boolean needsFormulaGuard(String value) {
        if (value.isEmpty()) {
            return false;
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '@') {
            return true;
        }
        return first == '-' && !value.matches("-\\d+(\\.\\d+)?");
    }
}
