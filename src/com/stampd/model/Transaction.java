package com.stampd.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Enregistre chaque mouvement (gain ou échange de récompense) sur une carte.
 */
public class Transaction {
    public enum Type {
        EARN,
        REDEEM
    }

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String id;
    private final String cardId;
    private final Type type;
    private final int amount;
    private final String description;
    private final String timestamp;

    public Transaction(String id, String cardId, Type type, int amount, String description) {
        this.id = id;
        this.cardId = cardId;
        this.type = type;
        this.amount = amount;
        this.description = description;
        this.timestamp = LocalDateTime.now().format(FORMATTER);
    }

    public String getId() {
        return id;
    }

    public String getCardId() {
        return cardId;
    }

    public Type getType() {
        return type;
    }

    public int getAmount() {
        return amount;
    }

    public String getDescription() {
        return description;
    }

    public String getTimestamp() {
        return timestamp;
    }
}
