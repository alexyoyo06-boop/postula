package dev.postula.integrations;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import dev.postula.applications.Modality;
import dev.postula.applications.Sources;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Saca los datos de una oferta de su HTML.
 *
 * <p>Casi todos los portales (InfoJobs, LinkedIn, Indeed, Glassdoor, Workday, Greenhouse, Lever, webs de
 * empresa...) publican un bloque JSON-LD {@code schema.org/JobPosting} para salir en Google Jobs.
 * Ese es el estándar que se lee primero; si no está, se usan las etiquetas Open Graph y el {@code <title>}.
 */
public final class JobPostingParser {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int MAX_DESCRIPTION = 1500;

    private JobPostingParser() {
    }

    public static JobDraft parse(String html, String url) {
        Document doc = Jsoup.parse(html, url);
        String source = sourceName(url);
        return findJobPosting(doc)
                .map(node -> fromJsonLd(node, url, source))
                .orElseGet(() -> fromMetaTags(doc, url, source));
    }

    static Optional<JsonNode> findJobPosting(Document doc) {
        for (Element script : doc.select("script[type=application/ld+json]")) {
            JsonNode root;
            try {
                root = JSON.readTree(script.data());
            } catch (JacksonException e) {
                continue; // JSON-LD mal formado: hay webs que lo tienen roto, se ignora
            }
            Optional<JsonNode> found = search(root);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    /** El JobPosting puede estar en la raíz, dentro de un array o dentro de "@graph". */
    private static Optional<JsonNode> search(JsonNode node) {
        if (node == null) {
            return Optional.empty();
        }
        if (node.isArray()) {
            for (JsonNode child : node) {
                Optional<JsonNode> r = search(child);
                if (r.isPresent()) {
                    return r;
                }
            }
            return Optional.empty();
        }
        if (node.isObject()) {
            if (hasType(node, "JobPosting")) {
                return Optional.of(node);
            }
            return search(node.get("@graph"));
        }
        return Optional.empty();
    }

    private static boolean hasType(JsonNode node, String type) {
        JsonNode t = node.get("@type");
        if (t == null) {
            return false;
        }
        if (t.isArray()) {
            for (JsonNode x : t) {
                if (type.equals(x.asString())) {
                    return true;
                }
            }
            return false;
        }
        return type.equals(t.asString());
    }

    static JobDraft fromJsonLd(JsonNode jp, String url, String source) {
        String title = text(jp.get("title"));
        String company = organizationName(jp.get("hiringOrganization"));
        String location = location(jp.get("jobLocation"));
        Modality modality = "TELECOMMUTE".equalsIgnoreCase(text(jp.get("jobLocationType"))) ? Modality.REMOTE : null;
        int[] salary = salary(jp.get("baseSalary"));
        String description = cleanDescription(text(jp.get("description")));
        String externalId = jp.has("identifier") ? text(jp.get("identifier").get("value")) : null;
        return new JobDraft(source, externalId, company, title, url, location, modality,
                salary[0] > 0 ? salary[0] : null, salary[1] > 0 ? salary[1] : null,
                date(text(jp.get("datePosted"))), description);
    }

    static JobDraft fromMetaTags(Document doc, String url, String source) {
        String title = firstNonBlank(meta(doc, "og:title"), doc.title());
        String description = cleanDescription(firstNonBlank(meta(doc, "og:description"), meta(doc, "description")));
        String[] guess = guessFromTitle(title, source);
        String company = guess[1] != null ? guess[1] : meta(doc, "og:site_name");
        return new JobDraft(source, null, company, guess[0], url, guess[2], null, null, null, null, description);
    }

    private static final java.util.regex.Pattern HIRING =
            java.util.regex.Pattern.compile("^(.+?) (?:hiring|busca|contrata) (.+?)(?: (?:in|en) (.+?))?(?: \\| .*)?$",
                    java.util.regex.Pattern.CASE_INSENSITIVE);

    /**
     * Sin JSON-LD, el título suele seguir patrones fijos:
     * "Holaluz hiring Frontend Developer in Barcelona | LinkedIn" o "Frontend Developer | Holaluz | LinkedIn".
     * Devuelve {puesto, empresa, ubicación}.
     */
    static String[] guessFromTitle(String title, String source) {
        if (title == null) {
            return new String[] { null, null, null };
        }
        java.util.regex.Matcher m = HIRING.matcher(title.trim());
        if (m.matches()) {
            return new String[] { m.group(2).trim(), m.group(1).trim(), m.group(3) == null ? null : m.group(3).trim() };
        }
        java.util.List<String> parts = new java.util.ArrayList<>(java.util.Arrays.stream(title.split("\\s+[|·–—]\\s+"))
                .map(String::trim).filter(x -> !x.isEmpty()).toList());
        if (!parts.isEmpty() && source != null && parts.getLast().equalsIgnoreCase(source)) {
            parts.removeLast(); // "... | LinkedIn"
        }
        if (parts.size() >= 2) {
            return new String[] { parts.get(0), parts.get(1), parts.size() >= 3 ? parts.get(2) : null };
        }
        return new String[] { title.trim(), null, null };
    }

    private static String organizationName(JsonNode org) {
        if (org == null) {
            return null;
        }
        if (org.isString()) {
            return org.asString();
        }
        if (org.isArray() && !org.isEmpty()) {
            return organizationName(org.get(0));
        }
        return text(org.get("name"));
    }

    /** jobLocation puede ser un Place o una lista de Places; nos quedamos con "Ciudad, Provincia". */
    private static String location(JsonNode loc) {
        if (loc == null) {
            return null;
        }
        List<String> places = new ArrayList<>();
        Iterable<JsonNode> items = loc.isArray() ? loc : List.of(loc);
        for (JsonNode place : items) {
            JsonNode address = place.get("address");
            if (address == null) {
                continue;
            }
            if (address.isString()) {
                places.add(address.asString());
                continue;
            }
            String city = text(address.get("addressLocality"));
            String region = text(address.get("addressRegion"));
            String joined = city != null && region != null && !city.equalsIgnoreCase(region)
                    ? city + ", " + region
                    : firstNonBlank(city, region, text(address.get("addressCountry")));
            if (joined != null && !places.contains(joined)) {
                places.add(joined);
            }
        }
        return places.isEmpty() ? null : String.join(" / ", places);
    }

    /** Devuelve {min, max} anualizados: mensual x12, semanal x52, diario x220, por hora x1760. */
    static int[] salary(JsonNode base) {
        if (base == null || !base.isObject()) {
            return new int[] { 0, 0 };
        }
        JsonNode value = base.get("value");
        double min;
        double max;
        String unit;
        if (value != null && value.isObject()) {
            min = number(value.get("minValue"), number(value.get("value"), 0));
            max = number(value.get("maxValue"), min);
            unit = text(value.get("unitText"));
        } else {
            min = number(value, 0);
            max = min;
            unit = text(base.get("unitText"));
        }
        int factor = switch (unit == null ? "YEAR" : unit.toUpperCase(Locale.ROOT)) {
            case "MONTH" -> 12;
            case "WEEK" -> 52;
            case "DAY" -> 220;
            case "HOUR" -> 1760;
            default -> 1;
        };
        return new int[] { (int) Math.round(min * factor), (int) Math.round(max * factor) };
    }

    private static double number(JsonNode n, double fallback) {
        if (n == null || n.isNull()) {
            return fallback;
        }
        if (n.isNumber()) {
            return n.asDouble();
        }
        try {
            return Double.parseDouble(n.asString().replaceAll("[^0-9.]", ""));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static LocalDate date(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return raw.length() <= 10 ? LocalDate.parse(raw) : OffsetDateTime.parse(raw).toLocalDate();
        } catch (DateTimeParseException e) {
            try {
                return LocalDate.parse(raw.substring(0, 10));
            } catch (RuntimeException ignored) {
                return null;
            }
        }
    }

    /** La descripción suele venir en HTML: se pasa a texto plano y se recorta. */
    static String cleanDescription(String raw) {
        if (raw == null) {
            return null;
        }
        String text = Jsoup.parse(raw).wholeText().replaceAll("[ \\t\\x0B\\f\\r]+", " ")
                .replaceAll("\\n\\s*\\n+", "\n\n").trim();
        if (text.isEmpty()) {
            return null;
        }
        return text.length() > MAX_DESCRIPTION ? text.substring(0, MAX_DESCRIPTION).trim() + "…" : text;
    }

    static String sourceName(String url) {
        return Sources.fromUrl(url);
    }

    private static String meta(Document doc, String name) {
        Element e = doc.selectFirst("meta[property=" + name + "], meta[name=" + name + "]");
        return e == null ? null : blankToNull(e.attr("content"));
    }

    private static String text(JsonNode n) {
        if (n == null || n.isNull() || n.isContainer()) {
            return null;
        }
        return blankToNull(n.asString());
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
