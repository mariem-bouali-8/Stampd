package com.stampd.exception;

/**
 * Levée lorsque le client tente d'échanger une récompense sans avoir assez de tampons/points.
 */
public class InsufficientBalanceException extends StampdException {
    public InsufficientBalanceException(String message) {
        super(message, 409);
    }
}
