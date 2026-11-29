package dev.postula.applications;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.postula.applications.ApplicationDtos.ApplicationRequest;
import dev.postula.applications.ApplicationDtos.ImportResult;
import dev.postula.common.BusinessRuleException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

/**
 * Exporta e importa candidaturas en CSV (compatible con Excel y Google Sheets).
 * La importación es "todo o nada por fila": las filas válidas entran y las erróneas se devuelven con su motivo.
 */
@Service
public class CsvService {

    static final String[] HEADERS = { "empresa", "puesto", "url", "ubicacion", "portal", "modalidad", "estado",
            "fecha_envio", "fecha_seguimiento", "salario_min", "salario_max", "notas" };

    private static final int MAX_ROWS = 1000;
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("d/M/uuuu");

    private final JobApplicationRepository repo;
    private final JobApplicationService service;
    private final Validator validator;

    public CsvService(JobApplicationRepository repo, JobApplicationService service, Validator validator) {
        this.repo = repo;
        this.service = service;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    public String export(UUID userId) {
        StringWriter out = new StringWriter();
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader(HEADERS).get();
        try (CSVPrinter printer = new CSVPrinter(out, format)) {
            for (JobApplication a : repo.findAllByUserIdOrderByCreatedAtDesc(userId)) {
                printer.printRecord(a.getCompany(), a.getPosition(), a.getUrl(), a.getLocation(),
                        a.getSource(), a.getModality(), a.getStatus(), a.getAppliedAt(), a.getFollowUpAt(),
                        a.getSalaryMin(), a.getSalaryMax(), a.getNotes());
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toString();
    }

    @Transactional
    public ImportResult importCsv(UUID userId, InputStream in) {
        List<String> errors = new ArrayList<>();
        List<JobApplication> valid = new ArrayList<>();
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader().setSkipHeaderRecord(true).setIgnoreHeaderCase(true).setTrim(true)
                .setIgnoreEmptyLines(true).get();
        try (Reader reader = new InputStreamReader(stripBom(in), StandardCharsets.UTF_8);
                var parser = format.parse(reader)) {
            if (!parser.getHeaderMap().containsKey("empresa") || !parser.getHeaderMap().containsKey("puesto")) {
                throw new BusinessRuleException("El CSV necesita al menos las columnas \"empresa\" y \"puesto\"");
            }
            for (CSVRecord row : parser) {
                if (row.getRecordNumber() > MAX_ROWS) {
                    errors.add("Se han ignorado las filas a partir de la " + (MAX_ROWS + 1));
                    break;
                }
                long line = row.getRecordNumber() + 1; // +1 por la cabecera
                try {
                    ApplicationRequest req = toRequest(row);
                    var violations = validator.validate(req);
                    if (!violations.isEmpty()) {
                        errors.add("Fila " + line + ": " + describe(violations));
                        continue;
                    }
                    valid.add(service.newApplication(userId, req));
                } catch (IllegalArgumentException | DateTimeParseException e) {
                    errors.add("Fila " + line + ": " + e.getMessage());
                }
            }
        } catch (IOException | java.io.UncheckedIOException e) {
            throw new BusinessRuleException("No se ha podido leer el CSV: " + e.getMessage());
        }
        repo.saveAll(valid);
        return new ImportResult(valid.size(), errors);
    }

    private static ApplicationRequest toRequest(CSVRecord r) {
        return new ApplicationRequest(get(r, "empresa"), get(r, "puesto"), get(r, "url"), get(r, "ubicacion"),
                get(r, "portal"), parseModality(get(r, "modalidad")), parseStatus(get(r, "estado")),
                parseInt(get(r, "salario_min")), parseInt(get(r, "salario_max")),
                parseDate(get(r, "fecha_envio")), parseDate(get(r, "fecha_seguimiento")), get(r, "notas"));
    }

    private static String get(CSVRecord r, String column) {
        if (!r.isMapped(column) || !r.isSet(column)) {
            return null;
        }
        String v = r.get(column);
        return v == null || v.isBlank() ? null : v;
    }

    /** Acepta tanto el valor interno (APPLIED) como la etiqueta en español ("Enviada"). */
    static ApplicationStatus parseStatus(String raw) {
        if (raw == null) {
            return null;
        }
        String key = simplify(raw);
        for (ApplicationStatus s : ApplicationStatus.values()) {
            if (simplify(s.name()).equals(key) || simplify(s.label()).equals(key)) {
                return s;
            }
        }
        throw new IllegalArgumentException("estado desconocido \"" + raw + "\"");
    }

    static Modality parseModality(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (simplify(raw)) {
            case "onsite", "presencial", "oficina" -> Modality.ONSITE;
            case "hybrid", "hibrido", "hibrida" -> Modality.HYBRID;
            case "remote", "remoto", "remota", "teletrabajo" -> Modality.REMOTE;
            default -> throw new IllegalArgumentException("modalidad desconocida \"" + raw + "\"");
        };
    }

    /** Admite 2026-11-21 (ISO) y 21/11/2026 (como lo exporta Excel en español). */
    static LocalDate parseDate(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.contains("/") ? LocalDate.parse(raw, DMY) : LocalDate.parse(raw);
    }

    static Integer parseInt(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("[\\s.€]", "");
        try {
            return Integer.valueOf(digits);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("\"" + raw + "\" no es un número");
        }
    }

    private static String simplify(String s) {
        String noAccents = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    private static String describe(java.util.Set<ConstraintViolation<ApplicationRequest>> violations) {
        return violations.stream()
                .map(v -> v.getPropertyPath() + " " + v.getMessage())
                .sorted()
                .reduce((a, b) -> a + "; " + b)
                .orElse("");
    }

    private static InputStream stripBom(InputStream in) throws IOException {
        var buffered = new java.io.BufferedInputStream(in);
        buffered.mark(3);
        byte[] bom = buffered.readNBytes(3);
        if (!(bom.length == 3 && bom[0] == (byte) 0xEF && bom[1] == (byte) 0xBB && bom[2] == (byte) 0xBF)) {
            buffered.reset();
        }
        return buffered;
    }
}
