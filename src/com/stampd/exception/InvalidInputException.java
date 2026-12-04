package com.stampd.exception;

/**
 * Levée lorsque les données envoyées par l'utilisateur sont vides ou invalides.
 */
public class InvalidInputException extends StampdException {
    public InvalidInputException(String message) {
        super(message, 400);
    }
}
