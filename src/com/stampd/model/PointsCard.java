package com.stampd.model;

import com.stampd.exception.InvalidInputException;

/**
 * Carte à points : convertit un montant dépensé (en DT) en points de fidélité.
 */
public class PointsCard extends LoyaltyCard {
    private final int pointsPerDinar;

    public PointsCard(String id, String qrToken, String customerId, String establishmentId, int pointsPerDinar) {
        super(id, qrToken, customerId, establishmentId);
        this.pointsPerDinar = pointsPerDinar > 0 ? pointsPerDinar : 10;
    }

    @Override
    public CardType getCardType() {
        return CardType.POINTS;
    }

    @Override
    public String getUnitLabel() {
        return "points";
    }

    @Override
    public int applyCredit(int spentDinars) throws InvalidInputException {
        if (spentDinars <= 0) {
            throw new InvalidInputException("Le montant dépensé doit être supérieur à 0 DT.");
        }
        int earned = spentDinars * pointsPerDinar;
        this.balance += earned;
        return earned;
    }

    public int getPointsPerDinar() {
        return pointsPerDinar;
    }
}
