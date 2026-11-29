package dev.postula.integrations;

import java.time.LocalDate;

import dev.postula.applications.Modality;

/**
 * Oferta "en bruto" que viene de fuera (un enlace o un buscador). Aún no está guardada:
 * el frontend la usa para rellenar el formulario y el usuario decide si la guarda.
 */
public record JobDraft(
        String source,
        String externalId,
        String company,
        String position,
        String url,
        String location,
        Modality modality,
        Integer salaryMin,
        Integer salaryMax,
        LocalDate publishedAt,
        String description) {
}
