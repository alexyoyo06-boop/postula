package dev.postula.integrations;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

import dev.postula.applications.ExternalApplication;
import dev.postula.common.BusinessRuleException;

/**
 * Lee las solicitudes de empleo de la exportación de datos de LinkedIn
 * (Ajustes → Privacidad de datos → Obtener una copia de tus datos → "Solicitudes de empleo").
 * Acepta el ZIP completo o el CSV suelto ("Job Applications.csv", a veces partido en _1, _2...).
 */
public final class LinkedInExportParser {

    public static final String SOURCE = "LinkedIn";
    private static final int MAX_ZIP_ENTRY_BYTES = 10 * 1024 * 1024;
    private static final int MAX_ZIP_ENTRIES = 2000;
    private static final Pattern JOB_ID = Pattern.compile("/jobs/view/(\\d+)");

    /** LinkedIn exporta fechas como "11/21/26, 3:24 PM" (formato de EE. UU.). */
    private static final DateTimeFormatter LINKEDIN_DATE = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("M/d/yy, h:mm a")
            .toFormatter(Locale.US);

    private LinkedInExportParser() {
    }

    public static List<ExternalApplication> parse(byte[] file, String filename, ZoneId zone) {
        boolean zip = (filename != null && filename.toLowerCase(Locale.ROOT).endsWith(".zip"))
                || (file.length > 1 && file[0] == 'P' && file[1] == 'K');
        List<ExternalApplication> out = new ArrayList<>();
        if (zip) {
            for (byte[] csv : csvFilesInZip(file)) {
                out.addAll(parseCsv(csv, zone));
            }
            if (out.isEmpty()) {
                throw new BusinessRuleException(
                        "El ZIP no contiene \"Job Applications.csv\". Al pedir la copia, marca «Solicitudes de empleo».");
            }
        } else {
            out.addAll(parseCsv(file, zone));
        }
        return out;
    }

    static List<ExternalApplication> parseCsv(byte[] bytes, ZoneId zone) {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader().setSkipHeaderRecord(true).setIgnoreHeaderCase(true).setTrim(true)
                .setIgnoreEmptyLines(true).get();
        List<ExternalApplication> out = new ArrayList<>();
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(stripBom(bytes)), StandardCharsets.UTF_8);
                var parser = format.parse(reader)) {
            if (!parser.getHeaderMap().containsKey("Company Name") || !parser.getHeaderMap().containsKey("Job Title")) {
                throw new BusinessRuleException("Este CSV no parece la exportación de solicitudes de LinkedIn");
            }
            for (CSVRecord r : parser) {
                String company = get(r, "Company Name");
                String title = get(r, "Job Title");
                if (company == null || title == null) {
                    continue;
                }
                String url = get(r, "Job Url");
                LocalDateTime when = parseDate(get(r, "Application Date"));
                out.add(new ExternalApplication(SOURCE, externalId(url, company, title, when), truncate(company, 150),
                        truncate(title, 150), truncate(url, 500), null,
                        when == null ? null : when.toLocalDate(),
                        when == null ? null : when.atZone(zone).toInstant(),
                        List.of()));
            }
        } catch (IOException | java.io.UncheckedIOException e) {
            throw new BusinessRuleException("No se ha podido leer el archivo de LinkedIn");
        }
        return out;
    }

    static LocalDateTime parseDate(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.replace(' ', ' ').replace(' ', ' ').trim();
        try {
            return LocalDateTime.parse(normalized, LINKEDIN_DATE);
        } catch (DateTimeParseException e) {
            try {
                return LocalDate.parse(normalized.substring(0, Math.min(10, normalized.length()))).atStartOfDay();
            } catch (DateTimeParseException ignored) {
                return null;
            }
        }
    }

    /** El id numérico de la oferta en la URL; si no hay URL, una clave estable a partir de los datos. */
    static String externalId(String url, String company, String title, LocalDateTime when) {
        if (url != null) {
            Matcher m = JOB_ID.matcher(url);
            if (m.find()) {
                return "job-" + m.group(1);
            }
            return truncate(url, 200);
        }
        return truncate((company + "|" + title + "|" + (when == null ? "" : when.toLocalDate())).toLowerCase(Locale.ROOT), 200);
    }

    /** Extrae los CSV de solicitudes, con límites contra ZIP bombs. */
    private static List<byte[]> csvFilesInZip(byte[] zip) {
        List<byte[]> found = new ArrayList<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry e;
            int entries = 0;
            while ((e = in.getNextEntry()) != null) {
                if (++entries > MAX_ZIP_ENTRIES) {
                    throw new BusinessRuleException("El ZIP tiene demasiados archivos");
                }
                String name = e.getName().replace('\\', '/');
                String base = name.substring(name.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
                if (!e.isDirectory() && base.startsWith("job applications") && base.endsWith(".csv")) {
                    found.add(readLimited(in));
                }
            }
        } catch (IOException ex) {
            throw new BusinessRuleException("El ZIP está dañado");
        }
        return found;
    }

    private static byte[] readLimited(InputStream in) throws IOException {
        byte[] data = in.readNBytes(MAX_ZIP_ENTRY_BYTES + 1);
        if (data.length > MAX_ZIP_ENTRY_BYTES) {
            throw new BusinessRuleException("Archivo demasiado grande dentro del ZIP");
        }
        return data;
    }

    private static String get(CSVRecord r, String col) {
        if (!r.isMapped(col) || !r.isSet(col)) {
            return null;
        }
        String v = r.get(col);
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private static byte[] stripBom(byte[] b) {
        if (b.length >= 3 && b[0] == (byte) 0xEF && b[1] == (byte) 0xBB && b[2] == (byte) 0xBF) {
            byte[] out = new byte[b.length - 3];
            System.arraycopy(b, 3, out, 0, out.length);
            return out;
        }
        return b;
    }
}
