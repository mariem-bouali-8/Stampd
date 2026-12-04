package com.stampd;

import com.stampd.exception.StampdException;
import com.stampd.model.CardType;
import com.stampd.model.Customer;
import com.stampd.model.Establishment;
import com.stampd.model.LoyaltyCard;
import com.stampd.service.StampdService;
import com.stampd.web.StampdServer;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Point d'entrée principal de l'application STAMPD.
 * Initialise les données de démonstration et démarre le serveur web sur http://localhost:8080.
 */
public class Main {
    public static void main(String[] args) throws IOException, StampdException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;

        StampdService service = new StampdService();
        seedDemoData(service);

        Path webRoot = Path.of("web");
        StampdServer server = new StampdServer(service, webRoot);
        server.start(port);

        System.out.println("====================================================");
        System.out.println("  STAMPD - Fidélité Digitale Cafés & Restaurants");
        System.out.println("  Serveur Java démarré sur : http://localhost:" + port);
        System.out.println("  Appuyez sur Ctrl+C pour arrêter.");
        System.out.println("====================================================");
    }

    public static void seedDemoData(StampdService service) throws StampdException {
        Establishment cafeMedina = service.createEstablishment("Café Medina", "Café", "Tunis");
        Establishment bistroCarthage = service.createEstablishment("Le Petit Bistro", "Restaurant", "La Marsa");

        service.addReward(cafeMedina.getId(), "1 Espresso ou Capucin Offert", 8, CardType.STAMPS);
        service.addReward(cafeMedina.getId(), "1 Formule Petit-Déjeuner", 15, CardType.STAMPS);
        service.addReward(bistroCarthage.getId(), "1 Dessert Maison Offert", 120, CardType.POINTS);
        service.addReward(bistroCarthage.getId(), "Remise 15 DT sur l'addition", 300, CardType.POINTS);

        Customer yasmine = service.registerCustomer("Yasmine Ben Ali", "+216 22 410 890", "yasmine@mail.tn");
        Customer amine = service.registerCustomer("Amine Trabelsi", "+216 55 128 340", "amine@mail.tn");

        LoyaltyCard card1 = service.issueCard(yasmine.getId(), cafeMedina.getId(), CardType.STAMPS, 8);
        service.earnByQrOrId(card1.getQrToken(), 5, "Visites de la semaine (+5 tampons)");

        LoyaltyCard card2 = service.issueCard(amine.getId(), bistroCarthage.getId(), CardType.POINTS, 10);
        service.earnByQrOrId(card2.getQrToken(), 15, "Déjeuner 15 DT");
    }
}

out/
*.class
sources.txt
.vscode/