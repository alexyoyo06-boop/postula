package dev.postula.stats;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import dev.postula.applications.ApplicationStatus;
import dev.postula.applications.JobApplication;
import dev.postula.applications.StatusChange;

/**
 * Cálculo de métricas a partir de las candidaturas y su historial.
 * Es una función pura (sin Spring, sin BD): recibe datos y la fecha de hoy, devuelve números.
 */
public final class StatsCalculator {

    static final int WEEKS = 12;
    static final String NO_SOURCE = "Sin portal";

    private StatsCalculator() {
    }

    public static Stats compute(List<JobApplication> apps, LocalDate today, ZoneId zone) {
        Map<ApplicationStatus, Long> byStatus = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus s : ApplicationStatus.values()) {
            byStatus.put(s, 0L);
        }

        int applied = 0;
        int responded = 0;
        int interviewed = 0;
        int offers = 0;
        long responseDaysSum = 0;
        int responseDaysCount = 0;
        int followUps = 0;
        Map<String, int[]> perSource = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        for (JobApplication a : apps) {
            byStatus.merge(a.getStatus(), 1L, Long::sum);
            if (a.needsFollowUp(today)) {
                followUps++;
            }
            if (a.getAppliedAt() == null) {
                continue; // guardadas sin enviar no cuentan para las tasas
            }
            applied++;
            List<StatusChange> history = a.getHistory();
            boolean gotResponse = reached(a, ApplicationStatus::isCompanyResponse);
            if (gotResponse) {
                responded++;
            }
            int[] src = perSource.computeIfAbsent(a.getSource() == null ? NO_SOURCE : a.getSource(), k -> new int[2]);
            src[0]++;
            if (gotResponse) {
                src[1]++;
            }
            if (reached(a, ApplicationStatus::isInterviewOrBeyond)) {
                interviewed++;
            }
            if (reached(a, s -> s == ApplicationStatus.OFFER || s == ApplicationStatus.ACCEPTED)) {
                offers++;
            }
            Optional<LocalDate> firstResponse = history.stream()
                    .filter(c -> c.getFromStatus() != null && c.getToStatus().isCompanyResponse())
                    .map(c -> LocalDate.ofInstant(c.getChangedAt(), zone))
                    .findFirst();
            if (firstResponse.isPresent()) {
                long days = Duration.between(a.getAppliedAt().atStartOfDay(),
                        firstResponse.get().atStartOfDay()).toDays();
                if (days >= 0) {
                    responseDaysSum += days;
                    responseDaysCount++;
                }
            }
        }

        return new Stats(
                apps.size(),
                byStatus,
                applied,
                ratio(responded, applied),
                ratio(interviewed, applied),
                ratio(offers, applied),
                responseDaysCount == 0 ? null : (double) responseDaysSum / responseDaysCount,
                followUps,
                weekly(apps, today),
                perSource.entrySet().stream()
                        .map(e -> new SourceStats(e.getKey(), e.getValue()[0], e.getValue()[1],
                                ratio(e.getValue()[1], e.getValue()[0])))
                        .sorted(java.util.Comparator.comparingInt(SourceStats::applied).reversed())
                        .toList());
    }

    /** ¿Ha pasado alguna vez por un estado que cumpla la condición? (el estado actual también cuenta) */
    private static boolean reached(JobApplication a, java.util.function.Predicate<ApplicationStatus> p) {
        return p.test(a.getStatus()) || a.getHistory().stream().anyMatch(c -> p.test(c.getToStatus()));
    }

    /** Candidaturas enviadas por semana (lunes a domingo), las últimas {@value #WEEKS} semanas. */
    static List<WeekCount> weekly(List<JobApplication> apps, LocalDate today) {
        LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate firstMonday = thisMonday.minusWeeks(WEEKS - 1);
        int[] counts = new int[WEEKS];
        for (JobApplication a : apps) {
            LocalDate d = a.getAppliedAt();
            if (d == null || d.isBefore(firstMonday) || d.isAfter(today)) {
                continue;
            }
            int week = (int) (Duration.between(firstMonday.atStartOfDay(), d.atStartOfDay()).toDays() / 7);
            counts[week]++;
        }
        List<WeekCount> result = new ArrayList<>(WEEKS);
        for (int i = 0; i < WEEKS; i++) {
            result.add(new WeekCount(firstMonday.plusWeeks(i), counts[i]));
        }
        return result;
    }

    private static double ratio(int part, int total) {
        return total == 0 ? 0 : Math.round(1000.0 * part / total) / 1000.0;
    }

    public record Stats(
            int total,
            Map<ApplicationStatus, Long> byStatus,
            int applied,
            double responseRate,
            double interviewRate,
            double offerRate,
            Double avgDaysToFirstResponse,
            int pendingFollowUps,
            List<WeekCount> weekly,
            List<SourceStats> bySource) {
    }

    /** Cuántas has enviado por cada portal y cuántas han tenido respuesta. */
    public record SourceStats(String source, int applied, int responded, double responseRate) {
    }

    public record WeekCount(LocalDate weekStart, int count) {
    }
}
