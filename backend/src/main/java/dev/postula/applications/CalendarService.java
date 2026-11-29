package dev.postula.applications;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Genera un calendario iCalendar (RFC 5545) con los recordatorios de seguimiento.
 * Se puede importar en Google Calendar, Outlook o Apple Calendar.
 */
@Service
public class CalendarService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC);

    private final JobApplicationRepository repo;
    private final Clock clock;

    public CalendarService(JobApplicationRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public String followUpCalendar(UUID userId) {
        Instant now = clock.instant();
        StringBuilder ics = new StringBuilder();
        line(ics, "BEGIN:VCALENDAR");
        line(ics, "VERSION:2.0");
        line(ics, "PRODID:-//Postula//Candidaturas//ES");
        line(ics, "CALSCALE:GREGORIAN");
        line(ics, "X-WR-CALNAME:Postula - seguimientos");
        for (JobApplication a : repo.findAllByUserIdOrderByCreatedAtDesc(userId)) {
            if (a.getFollowUpAt() == null || !a.getStatus().awaitsCompany()) {
                continue;
            }
            LocalDate day = a.getFollowUpAt();
            line(ics, "BEGIN:VEVENT");
            line(ics, "UID:" + a.getId() + "@postula");
            line(ics, "DTSTAMP:" + STAMP.format(now));
            line(ics, "DTSTART;VALUE=DATE:" + DATE.format(day));
            line(ics, "DTEND;VALUE=DATE:" + DATE.format(day.plusDays(1)));
            line(ics, "SUMMARY:" + escape("Seguimiento: " + a.getPosition() + " en " + a.getCompany()));
            String description = "Estado: " + a.getStatus().label()
                    + (a.getUrl() != null ? "\nOferta: " + a.getUrl() : "");
            line(ics, "DESCRIPTION:" + escape(description));
            line(ics, "END:VEVENT");
        }
        line(ics, "END:VCALENDAR");
        return ics.toString();
    }

    /** RFC 5545: escapar \ ; , y saltos de línea; plegar líneas de más de 75 octetos. */
    static String escape(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n");
    }

    private static void line(StringBuilder sb, String content) {
        int max = 73;
        String rest = content;
        boolean first = true;
        while (rest.length() > max) {
            sb.append(first ? "" : " ").append(rest, 0, max).append("\r\n");
            rest = rest.substring(max);
            first = false;
        }
        sb.append(first ? "" : " ").append(rest).append("\r\n");
    }
}
