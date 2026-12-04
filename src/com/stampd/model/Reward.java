package com.stampd.model;

/**
 * Récompense proposée par un établissement (café offert, dessert, remise...).
 */
public class Reward {
    private final String id;
    private final String establishmentId;
    private String title;
    private int cost;
    private CardType requiredCardType;

    public Reward(String id, String establishmentId, String title, int cost, CardType requiredCardType) {
        this.id = id;
        this.establishmentId = establishmentId;
        this.title = title;
        this.cost = cost;
        this.requiredCardType = requiredCardType;
    }

    public String getId() {
        return id;
    }

    public String getEstablishmentId() {
        return establishmentId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getCost() {
        return cost;
    }

    public void setCost(int cost) {
        this.cost = cost;
    }

    public CardType getRequiredCardType() {
        return requiredCardType;
    }

    public void setRequiredCardType(CardType requiredCardType) {
        this.requiredCardType = requiredCardType;
    }
}
