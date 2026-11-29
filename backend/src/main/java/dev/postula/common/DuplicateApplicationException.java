package dev.postula.common;

import java.util.UUID;

/** Ya existe una candidatura con ese enlace: devolvemos su id para que el cliente pueda abrirla. */
public class DuplicateApplicationException extends RuntimeException {

    private final UUID existingId;

    public DuplicateApplicationException(UUID existingId) {
        super("Ya tenías guardada esta oferta");
        this.existingId = existingId;
    }

    public UUID getExistingId() {
        return existingId;
    }
}
