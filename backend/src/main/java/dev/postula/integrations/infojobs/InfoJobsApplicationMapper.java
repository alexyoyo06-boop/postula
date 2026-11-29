package dev.postula.integrations.infojobs;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import dev.postula.applications.ApplicationStatus;
import dev.postula.applications.ExternalApplication;
import tools.jackson.databind.JsonNode;

/**
 * Traduce una inscripción de la API de InfoJobs (GET /api/5/application) a una candidatura de Postula.
 *
 * <p>InfoJobs no tiene un campo "estado": lo deducimos de sus banderas y eventos.
 * <ul>
 *   <li>{@code inProcessEvent} → la empresa te mantiene en el proceso → Entrevista</li>
 *   <li>{@code rejected} → Rechazada</li>
 *   <li>{@code processClosed} u {@code offerRemoved} sin más → proceso cerrado → Rechazada</li>
 *   <li>lo demás (inscrito, CV recibido o leído) → Enviada</li>
 * </ul>
 */
public final class InfoJobsApplicationMapper {

    public static final String SOURCE = "InfoJobs";

    /** InfoJobs usa "2020-05-22T10:30:48.000+0000" (offset sin dos puntos). */
    private static final DateTimeFormatter IJ_DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSZ");

    private InfoJobsApplicationMapper() {
    }

    public static ExternalApplication map(JsonNode app, ZoneId zone) {
        JsonNode offer = app.path("jobOffer");
        Instant applied = instant(app.get("date"));
        List<ExternalApplication.Step> steps = new ArrayList<>();

        Instant inProcess = eventDate(app, "inProcessEvent");
        if (inProcess != null) {
            steps.add(new ExternalApplication.Step(ApplicationStatus.INTERVIEW, inProcess,
                    "InfoJobs: sigues en el proceso de selección"));
        }

        boolean rejected = app.path("rejected").asBoolean(false);
        boolean closed = app.path("processClosed").asBoolean(false);
        boolean removed = app.path("offerRemoved").asBoolean(false);
        if (rejected || closed || removed) {
            Instant when = firstNonNull(eventDate(app, "processClosedEvent"), eventDate(app, "offerRemovedEvent"),
                    eventDate(app, "lastEvent"), applied, Instant.now());
            String note = rejected ? "InfoJobs: candidatura descartada"
                    : closed ? "InfoJobs: la empresa ha cerrado el proceso"
                    : "InfoJobs: la oferta se ha retirado";
            steps.add(new ExternalApplication.Step(ApplicationStatus.REJECTED, when, note));
        }

        return new ExternalApplication(
                SOURCE,
                text(app.get("code")),
                firstNonNull(text(offer.get("company")), "Empresa confidencial"),
                firstNonNull(text(offer.get("title")), "Oferta de InfoJobs"),
                null,
                text(offer.get("city")),
                applied == null ? null : applied.atZone(zone).toLocalDate(),
                applied,
                steps);
    }

    private static Instant eventDate(JsonNode app, String field) {
        JsonNode e = app.get(field);
        return e == null || e.isNull() ? null : instant(e.get("date"));
    }

    static Instant instant(JsonNode n) {
        String s = text(n);
        if (s == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(s, IJ_DATE).toInstant();
        } catch (DateTimeParseException e) {
            try {
                return OffsetDateTime.parse(s).toInstant();
            } catch (DateTimeParseException ignored) {
                return null;
            }
        }
    }

    private static String text(JsonNode n) {
        if (n == null || n.isNull() || n.isContainer()) {
            return null;
        }
        String s = n.asString();
        return s == null || s.isBlank() ? null : s.trim();
    }

    @SafeVarargs
    private static <T> T firstNonNull(T... values) {
        for (T v : values) {
            if (v != null) {
                return v;
            }
        }
        return null;
    }
}
