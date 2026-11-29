package dev.postula.integrations;

import java.time.LocalDate;

import org.jsoup.Jsoup;

import tools.jackson.databind.JsonNode;

/** Pequeños ayudantes para leer respuestas JSON de APIs de terceros, que no siempre son consistentes. */
final class Json {

    private Json() {
    }

    static String text(JsonNode node, String... path) {
        JsonNode n = node;
        for (String p : path) {
            if (n == null) {
                return null;
            }
            n = n.get(p);
        }
        if (n == null || n.isNull() || n.isContainer()) {
            return null;
        }
        String s = n.asString();
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Quita etiquetas HTML que algunas APIs meten en los títulos (p. ej. &lt;strong&gt;). */
    static String plain(String s) {
        return s == null ? null : Jsoup.parse(s).text();
    }

    /** "24.000 €", "24000", 24000.0 → 24000. */
    static Integer money(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            int v = (int) Math.round(node.asDouble());
            return v > 0 ? v : null;
        }
        String digits = node.asString().replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            return null;
        }
        try {
            int v = Integer.parseInt(digits);
            return v > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static LocalDate date(String iso) {
        if (iso == null || iso.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(iso.substring(0, 10));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
