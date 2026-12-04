package com.stampd;

import com.stampd.exception.DuplicateEntryException;
import com.stampd.exception.EntityNotFoundException;
import com.stampd.exception.InsufficientBalanceException;
import com.stampd.exception.InvalidInputException;
import com.stampd.model.CardType;
import com.stampd.model.Customer;
import com.stampd.model.Establishment;
import com.stampd.model.LoyaltyCard;
import com.stampd.model.Reward;
import com.stampd.model.Transaction;
import com.stampd.service.StampdService;
import com.stampd.util.JsonUtil;
import com.stampd.util.QrCodeGenerator;
import java.util.Map;

/**
 * Suite de tests unitaires autonome en Java pur (sans dépendance JUnit externe).
 */
public class StampdTest {
    private static int passed = 0;

    @FunctionalInterface
    interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        testStampCardEarnAndRedeem();
        testPointsCardPolymorphism();
        testInsufficientBalanceThrows();
        testDuplicateEmailAndDuplicateCardThrow();
        testEntityNotFoundThrows();
        testInvalidInputAndTypeMismatchThrow();
        testQrCodeAndJsonUtil();

        System.out.println("SUCCES : " + passed + " tests unitaires passes sans erreur.");
    }

    private static void testStampCardEarnAndRedeem() throws Exception {
        StampdService s = new StampdService();
        Establishment est = s.createEstablishment("Café Medina", "Café", "Tunis");
        Reward rw = s.addReward(est.getId(), "Espresso Offert", 5, CardType.STAMPS);
        Customer c = s.registerCustomer("Yasmine", "22111222", "yasmine@test.tn");
        LoyaltyCard card = s.issueCard(c.getId(), est.getId(), CardType.STAMPS, 5);

        s.earnByQrOrId(card.getQrToken(), 3, "Matin");
        s.earnByQrOrId(card.getId(), 3, "Après-midi");
        assertEquals(6, card.getBalance(), "Le solde doit être de 6 tampons");

        Transaction redeemTx = s.redeemReward(card.getQrToken(), rw.getId());
        assertEquals(Transaction.Type.REDEEM, redeemTx.getType(), "La transaction doit être REDEEM");
        assertEquals(1, card.getBalance(), "Il doit rester 1 tampon après échange");
        passed++;
    }

    private static void testPointsCardPolymorphism() throws Exception {
        StampdService s = new StampdService();
        Establishment est = s.createEstablishment("Le Bistro", "Restaurant", "Sfax");
        Customer c = s.registerCustomer("Amine", "55111222", "amine@test.tn");
        LoyaltyCard card = s.issueCard(c.getId(), est.getId(), CardType.POINTS, 10);

        Transaction tx = s.earnByQrOrId(card.getQrToken(), 12, "Déjeuner");
        assertEquals(120, tx.getAmount(), "12 DT * 10 = 120 points");
        assertEquals(120, card.getBalance(), "Le solde doit être 120 points");
        passed++;
    }

    private static void testInsufficientBalanceThrows() throws Exception {
        StampdService s = new StampdService();
        Establishment est = s.createEstablishment("Café Oasis", "Café", "Gabès");
        Reward rw = s.addReward(est.getId(), "Gâteau", 8, CardType.STAMPS);
        Customer c = s.registerCustomer("Sami", "99111222", "sami@test.tn");
        LoyaltyCard card = s.issueCard(c.getId(), est.getId(), CardType.STAMPS, 8);
        s.earnByQrOrId(card.getQrToken(), 2, null);

        assertThrows(InsufficientBalanceException.class, () -> s.redeemReward(card.getQrToken(), rw.getId()));
        passed++;
    }

    private static void testDuplicateEmailAndDuplicateCardThrow() throws Exception {
        StampdService s = new StampdService();
        Establishment est = s.createEstablishment("Café Jazz", "Café", "Tunis");
        Customer c = s.registerCustomer("Nour", "20111222", "nour@test.tn");
        s.issueCard(c.getId(), est.getId(), CardType.STAMPS, 8);

        assertThrows(DuplicateEntryException.class,
                () -> s.registerCustomer("Nour 2", "20999888", "NOUR@test.tn"));
        assertThrows(DuplicateEntryException.class,
                () -> s.issueCard(c.getId(), est.getId(), CardType.STAMPS, 8));
        passed++;
    }

    private static void testEntityNotFoundThrows() throws Exception {
        StampdService s = new StampdService();
        assertThrows(EntityNotFoundException.class, () -> s.earnByQrOrId("QR-INCONNU", 1, null));
        passed++;
    }

    private static void testInvalidInputAndTypeMismatchThrow() throws Exception {
        StampdService s = new StampdService();
        assertThrows(InvalidInputException.class, () -> s.createEstablishment("   ", "Café", "Tunis"));

        Establishment est = s.createEstablishment("Café Bleu", "Café", "Sousse");
        Reward ptsReward = s.addReward(est.getId(), "Dessert", 100, CardType.POINTS);
        Customer c = s.registerCustomer("Lina", "24555666", "lina@test.tn");
        LoyaltyCard stampCard = s.issueCard(c.getId(), est.getId(), CardType.STAMPS, 8);
        s.earnByQrOrId(stampCard.getQrToken(), 5, null);

        assertThrows(InvalidInputException.class, () -> s.earnByQrOrId(stampCard.getQrToken(), 0, null));
        assertThrows(InvalidInputException.class, () -> s.redeemReward(stampCard.getQrToken(), ptsReward.getId()));
        passed++;
    }

    private static void testQrCodeAndJsonUtil() {
        boolean[][] matrix = QrCodeGenerator.encode("STAMPD-CARD-1001");
        assertEquals(25, matrix.length, "Version 2 QR doit avoir une taille 25x25");
        String svg = QrCodeGenerator.toSvg("STAMPD-CARD-1001", 6);
        if (!svg.startsWith("<svg") || !svg.contains("</svg>")) {
            throw new AssertionError("SVG QR invalide");
        }

        Map<String, String> parsed = JsonUtil.parseFlatObject("{\"name\":\"Café \\\"Medina\\\"\",\"cost\":8}");
        assertEquals("Café \"Medina\"", parsed.get("name"), "Le parsing JSON doit gérer les guillemets échappés");
        assertEquals("8", parsed.get("cost"), "Le parsing JSON doit extraire les nombres");
        passed++;
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " (attendu=" + expected + ", obtenu=" + actual + ")");
        }
    }

    private static void assertThrows(Class<? extends Throwable> expectedType, ThrowingRunnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            if (expectedType.isInstance(t)) {
                return;
            }
            throw new AssertionError("Exception attendue " + expectedType.getSimpleName()
                    + " mais reçu " + t.getClass().getSimpleName() + ": " + t.getMessage());
        }
        throw new AssertionError("Exception attendue " + expectedType.getSimpleName() + " non levée");
    }
}
