package dev.postula.applications;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Detecta el portal de empleo a partir del dominio del enlace. */
public final class Sources {

    public static final String COMPANY_SITE = "Web de la empresa";

    private static final Map<String, String> KNOWN = new LinkedHashMap<>();

    static {
        KNOWN.put("infojobs", "InfoJobs");
        KNOWN.put("linkedin", "LinkedIn");
        KNOWN.put("indeed", "Indeed");
        KNOWN.put("glassdoor", "Glassdoor");
        KNOWN.put("tecnoempleo", "Tecnoempleo");
        KNOWN.put("adzuna", "Adzuna");
        KNOWN.put("jobandtalent", "Jobandtalent");
        KNOWN.put("domestika", "Domestika");
        KNOWN.put("getmanfred", "Manfred");
        KNOWN.put("welcometothejungle", "Welcome to the Jungle");
        KNOWN.put("talent.com", "Talent.com");
        KNOWN.put("infoempleo", "Infoempleo");
        KNOWN.put("turijobs", "Turijobs");
        KNOWN.put("milanuncios", "Milanuncios");
    }

    private Sources() {
    }

    /** "https://www.infojobs.net/..." -> "InfoJobs"; un dominio desconocido -> "Web de la empresa". */
    public static String fromUrl(String url) {
        String host;
        try {
            host = URI.create(url.trim()).getHost();
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (host == null) {
            return null;
        }
        host = host.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> e : KNOWN.entrySet()) {
            if (host.contains(e.getKey())) {
                return e.getValue();
            }
        }
        return COMPANY_SITE;
    }
}
