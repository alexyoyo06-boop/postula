package dev.postula.common;

/** Una petición bien formada que viola una regla del dominio (p. ej. una transición de estado no permitida). */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
