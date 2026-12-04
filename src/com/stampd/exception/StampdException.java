package com.stampd.exception;

/**
 * Exception métier de base pour l'application STAMPD.
 */
public class StampdException extends Exception {
    private final int httpStatus;

    public StampdException(String message, int httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
