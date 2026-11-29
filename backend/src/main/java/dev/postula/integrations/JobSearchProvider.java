package dev.postula.integrations;

import java.util.List;

/**
 * Un buscador de ofertas externo. Añadir otro portal es crear una clase más que implemente esto:
 * el servicio los descubre todos por inyección y los consulta en paralelo.
 */
public interface JobSearchProvider {

    /** Nombre visible, p. ej. "InfoJobs". */
    String name();

    /** false si faltan credenciales: el portal se muestra como "no configurado" y no se consulta. */
    boolean isConfigured();

    List<JobDraft> search(String query, String location);
}
