package com.stampd.model;

import com.stampd.exception.InvalidInputException;

/**
 * Carte à tampons : chaque passage ajoute directement un nombre de tampons.
 */
public class StampCard extends LoyaltyCard {
    private final int stampsGoal;

    public StampCard(String id, String qrToken, String customerId, String establishmentId, int stampsGoal) {
        super(id, qrToken, customerId, establishmentId);
        this.stampsGoal = stampsGoal > 0 ? stampsGoal : 8;
    }

    @Override
    public CardType getCardType() {
        return CardType.STAMPS;
    }

    @Override
    public String getUnitLabel() {
        return "tampons";
    }

    @Override
    public int applyCredit(int stampsToAdd) throws InvalidInputException {
        if (stampsToAdd <= 0) {
            throw new InvalidInputException("Le nombre de tampons doit être supérieur à 0.");
        }
        this.balance += stampsToAdd;
        return stampsToAdd;
    }

    public int getStampsGoal() {
        return stampsGoal;
    }
}
