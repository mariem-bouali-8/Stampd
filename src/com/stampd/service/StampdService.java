package com.stampd.service;

import com.stampd.exception.DuplicateEntryException;
import com.stampd.exception.EntityNotFoundException;
import com.stampd.exception.InsufficientBalanceException;
import com.stampd.exception.InvalidInputException;
import com.stampd.model.CardType;
import com.stampd.model.Customer;
import com.stampd.model.Establishment;
import com.stampd.model.LoyaltyCard;
import com.stampd.model.PointsCard;
import com.stampd.model.Reward;
import com.stampd.model.StampCard;
import com.stampd.model.Transaction;
import com.stampd.repository.InMemoryRepository;
import com.stampd.repository.Repository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Couche métier centrale de STAMPD : gère établissements, clients, cartes,
 * QR codes, tamponnage/points et échange de récompenses.
 */
public class StampdService {
    private final Repository<Establishment, String> establishmentRepo = new InMemoryRepository<>();
    private final Repository<Customer, String> customerRepo = new InMemoryRepository<>();
    private final Repository<LoyaltyCard, String> cardRepo = new InMemoryRepository<>();

    // Index HashMap pour retrouver une carte par son QR token en O(1)
    private final Map<String, String> qrTokenToCardId = new HashMap<>();

    // HashSet pour garantir l'unicité des emails clients et des paires (client+établissement+type)
    private final Set<String> registeredEmails = new HashSet<>();
    private final Set<String> activeCardKeys = new HashSet<>();

    // Historique global chronologique des transactions
    private final List<Transaction> allTransactions = new ArrayList<>();

    private int estSeq = 1;
    private int custSeq = 1;
    private int cardSeq = 1001;
    private int rewardSeq = 1;
    private int txSeq = 1;

    public synchronized Establishment createEstablishment(String name, String category, String city)
            throws InvalidInputException {
        String cleanName = requireNonBlank(name, "Le nom de l'établissement est obligatoire.");
        String cleanCat = requireNonBlank(category, "La catégorie est obligatoire (ex: Café, Restaurant).");
        String cleanCity = requireNonBlank(city, "La ville est obligatoire.");

        String id = "EST-" + estSeq++;
        Establishment est = new Establishment(id, cleanName, cleanCat, cleanCity);
        establishmentRepo.save(id, est);
        return est;
    }

    public synchronized Reward addReward(String establishmentId, String title, int cost, CardType type)
            throws EntityNotFoundException, InvalidInputException {
        Establishment est = getEstablishment(establishmentId);
        String cleanTitle = requireNonBlank(title, "Le titre de la récompense est obligatoire.");
        if (cost <= 0) {
            throw new InvalidInputException("Le coût de la récompense doit être supérieur à 0.");
        }
        if (type == null) {
            throw new InvalidInputException("Le type de carte (STAMPS ou POINTS) est obligatoire.");
        }

        String id = "REW-" + rewardSeq++;
        Reward reward = new Reward(id, establishmentId, cleanTitle, cost, type);
        est.addReward(reward);
        return reward;
    }

    public synchronized Customer registerCustomer(String fullName, String phone, String email)
            throws InvalidInputException, DuplicateEntryException {
        String cleanName = requireNonBlank(fullName, "Le nom complet du client est obligatoire.");
        String cleanPhone = requireNonBlank(phone, "Le numéro de téléphone est obligatoire.");
        String cleanEmail = requireNonBlank(email, "L'adresse email est obligatoire.").toLowerCase();

        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            throw new InvalidInputException("Format d'email invalide : " + cleanEmail);
        }
        if (!registeredEmails.add(cleanEmail)) {
            throw new DuplicateEntryException("Un client utilise déjà cet email : " + cleanEmail);
        }

        String id = "CUST-" + custSeq++;
        Customer customer = new Customer(id, cleanName, cleanPhone, cleanEmail);
        customerRepo.save(id, customer);
        return customer;
    }

    public synchronized LoyaltyCard issueCard(String customerId, String establishmentId, CardType cardType, int ruleParam)
            throws EntityNotFoundException, DuplicateEntryException, InvalidInputException {
        getCustomer(customerId);
        getEstablishment(establishmentId);
        if (cardType == null) {
            throw new InvalidInputException("Le type de carte est obligatoire.");
        }

        String uniquenessKey = customerId + "|" + establishmentId + "|" + cardType.name();
        if (!activeCardKeys.add(uniquenessKey)) {
            throw new DuplicateEntryException(
                    "Ce client possède déjà une carte " + cardType + " dans cet établissement.");
        }

        int num = cardSeq++;
        String cardId = "CARD-" + num;
        String qrToken = "STAMPD-" + cardId;

        LoyaltyCard card;
        if (cardType == CardType.STAMPS) {
            card = new StampCard(cardId, qrToken, customerId, establishmentId, ruleParam > 0 ? ruleParam : 8);
        } else {
            card = new PointsCard(cardId, qrToken, customerId, establishmentId, ruleParam > 0 ? ruleParam : 10);
        }

        cardRepo.save(cardId, card);
        qrTokenToCardId.put(qrToken, cardId);
        return card;
    }

    /**
     * Scanne le QR Code (ou utilise l'ID de carte) pour ajouter des tampons ou des points.
     */
    public synchronized Transaction earnByQrOrId(String qrOrCardId, int amount, String note)
            throws EntityNotFoundException, InvalidInputException {
        LoyaltyCard card = resolveCard(qrOrCardId);
        int credited = card.applyCredit(amount);

        String txId = "TX-" + txSeq++;
        String label = (note != null && !note.isBlank())
                ? note.trim()
                : (card.getCardType() == CardType.STAMPS
                        ? "Passage validé (+" + credited + " tampons)"
                        : "Achat " + amount + " DT (+" + credited + " points)");

        Transaction tx = new Transaction(txId, card.getId(), Transaction.Type.EARN, credited, label);
        card.recordTransaction(tx);
        allTransactions.add(tx);
        return tx;
    }

    /**
     * Échange une récompense contre des tampons ou points sur la carte du client.
     */
    public synchronized Transaction redeemReward(String qrOrCardId, String rewardId)
            throws EntityNotFoundException, InvalidInputException, InsufficientBalanceException {
        LoyaltyCard card = resolveCard(qrOrCardId);
        Establishment est = getEstablishment(card.getEstablishmentId());

        Reward reward = est.getRewards().stream()
                .filter(r -> r.getId().equals(rewardId))
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Récompense introuvable : " + rewardId));

        if (reward.getRequiredCardType() != card.getCardType()) {
            throw new InvalidInputException(
                    "Type incompatible : cette récompense demande une carte " + reward.getRequiredCardType()
                            + ", mais la carte scannée est de type " + card.getCardType() + ".");
        }

        String txId = "TX-" + txSeq++;
        card.redeem(reward.getCost(), reward.getTitle(), txId);
        List<Transaction> cardTxs = card.getTransactions();
        Transaction latest = cardTxs.get(cardTxs.size() - 1);
        allTransactions.add(latest);
        return latest;
    }

    public synchronized LoyaltyCard resolveCard(String qrOrCardId)
            throws InvalidInputException, EntityNotFoundException {
        String key = requireNonBlank(qrOrCardId, "Veuillez saisir ou scanner un code QR / ID de carte.").toUpperCase();
        String mappedId = qrTokenToCardId.getOrDefault(key, key);
        return cardRepo.findById(mappedId)
                .orElseThrow(() -> new EntityNotFoundException("Aucune carte trouvée pour le code : " + key));
    }

    public synchronized Establishment getEstablishment(String id) throws EntityNotFoundException {
        return establishmentRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Établissement introuvable : " + id));
    }

    public synchronized Customer getCustomer(String id) throws EntityNotFoundException {
        return customerRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Client introuvable : " + id));
    }

    public synchronized List<Establishment> listEstablishments() {
        return establishmentRepo.findAll();
    }

    public synchronized List<Customer> listCustomers() {
        return customerRepo.findAll();
    }

    public synchronized List<LoyaltyCard> listCards() {
        return cardRepo.findAll();
    }

    public synchronized List<Transaction> listTransactions() {
        return new ArrayList<>(allTransactions);
    }

    private String requireNonBlank(String value, String errorMessage) throws InvalidInputException {
        if (value == null || value.isBlank()) {
            throw new InvalidInputException(errorMessage);
        }
        return value.trim();
    }
}
