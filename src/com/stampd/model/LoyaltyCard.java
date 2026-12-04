package com.stampd.model;

import com.stampd.exception.InsufficientBalanceException;
import com.stampd.exception.InvalidInputException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Classe abstraite représentant une carte de fidélité numérique STAMPD.
 * Illustre l'abstraction, l'héritage et le polymorphisme avec StampCard et PointsCard.
 */
public abstract class LoyaltyCard {
    private final String id;
    private final String qrToken;
    private final String customerId;
    private final String establishmentId;
    protected int balance;
    private final List<Transaction> transactions = new ArrayList<>();

    protected LoyaltyCard(String id, String qrToken, String customerId, String establishmentId) {
        this.id = id;
        this.qrToken = qrToken;
        this.customerId = customerId;
        this.establishmentId = establishmentId;
        this.balance = 0;
    }

    public abstract CardType getCardType();

    public abstract String getUnitLabel();

    /**
     * Calcule le crédit gagné selon le type de carte (polymorphisme).
     *
     * @param inputValue nombre de tampons ou montant dépensé en DT
     * @return unités de fidélité créditées
     */
    public abstract int applyCredit(int inputValue) throws InvalidInputException;

    /**
     * Déduit le coût d'une récompense si le solde est suffisant.
     */
    public void redeem(int cost, String rewardTitle, String txId)
            throws InvalidInputException, InsufficientBalanceException {
        if (cost <= 0) {
            throw new InvalidInputException("Le coût de la récompense doit être positif.");
        }
        if (balance < cost) {
            throw new InsufficientBalanceException(
                    "Solde insuffisant : " + balance + " " + getUnitLabel()
                            + " disponibles, " + cost + " requis.");
        }
        balance -= cost;
        recordTransaction(new Transaction(txId, id, Transaction.Type.REDEEM, cost, "Échange : " + rewardTitle));
    }

    public void recordTransaction(Transaction transaction) {
        transactions.add(transaction);
    }

    public String getId() {
        return id;
    }

    public String getQrToken() {
        return qrToken;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getEstablishmentId() {
        return establishmentId;
    }

    public int getBalance() {
        return balance;
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }
}
