package com.stampd.exception;

/**
 * Levée en cas de doublon (ex: même email client ou même client ayant déjà une carte de ce type dans le même café).
 */
public class DuplicateEntryException extends StampdException {
    public DuplicateEntryException(String message) {
        super(message, 409);
    }
}
