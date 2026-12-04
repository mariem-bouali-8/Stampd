package com.stampd.exception;

/**
 * Levée lorsqu'un client, un établissement, une carte ou une récompense est introuvable.
 */
public class EntityNotFoundException extends StampdException {
    public EntityNotFoundException(String message) {
        super(message, 404);
    }
}
