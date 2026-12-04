package com.stampd.web;

import com.stampd.exception.InvalidInputException;
import com.stampd.exception.StampdException;
import com.stampd.model.CardType;
import com.stampd.model.Customer;
import com.stampd.model.Establishment;
import com.stampd.model.LoyaltyCard;
import com.stampd.model.PointsCard;
import com.stampd.model.Reward;
import com.stampd.model.StampCard;
import com.stampd.model.Transaction;
import com.stampd.service.StampdService;
import com.stampd.util.JsonUtil;
import com.stampd.util.QrCodeGenerator;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Serveur HTTP intégré basé sur jdk.httpserver (aucun framework externe requis).
 * Expose l'interface web STAMPD et l'API REST JSON/SVG.
 */
public class StampdServer {
    private final StampdService service;
    private final Path webRoot;
    private HttpServer server;

    public StampdServer(StampdService service, Path webRoot) {
        this.service = service;
        this.webRoot = webRoot;
    }

    public void start(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", this::handleRoot);
        server.createContext("/api/state", this::handleState);
        server.createContext("/api/qr", this::handleQr);
        server.createContext("/api/establishments", exchange -> handleAction(exchange, "POST", body -> {
            Establishment est = service.createEstablishment(
                    body.get("name"), body.get("category"), body.get("city"));
            return "{\"id\":" + JsonUtil.quote(est.getId()) + ",\"message\":\"Établissement créé\"}";
        }));
        server.createContext("/api/rewards", exchange -> handleAction(exchange, "POST", body -> {
            CardType type = parseCardType(body.get("cardType"));
            int cost = parsePositiveInt(body.get("cost"), "Le coût doit être un entier valide.");
            Reward reward = service.addReward(body.get("establishmentId"), body.get("title"), cost, type);
            return "{\"id\":" + JsonUtil.quote(reward.getId()) + ",\"message\":\"Récompense ajoutée\"}";
        }));
        server.createContext("/api/customers", exchange -> handleAction(exchange, "POST", body -> {
            Customer c = service.registerCustomer(body.get("fullName"), body.get("phone"), body.get("email"));
            return "{\"id\":" + JsonUtil.quote(c.getId()) + ",\"message\":\"Client inscrit\"}";
        }));
        server.createContext("/api/cards", exchange -> handleAction(exchange, "POST", body -> {
            CardType type = parseCardType(body.get("cardType"));
            int ruleParam = parseOptionalInt(body.get("ruleParam"), type == CardType.STAMPS ? 8 : 10);
            LoyaltyCard card = service.issueCard(
                    body.get("customerId"), body.get("establishmentId"), type, ruleParam);
            return "{\"id\":" + JsonUtil.quote(card.getId())
                    + ",\"qrToken\":" + JsonUtil.quote(card.getQrToken())
                    + ",\"message\":\"Carte créée avec succès\"}";
        }));
        server.createContext("/api/cards/earn", exchange -> handleAction(exchange, "POST", body -> {
            int amount = parsePositiveInt(body.get("amount"), "La valeur doit être un entier positif.");
            Transaction tx = service.earnByQrOrId(body.get("qrOrCardId"), amount, body.get("note"));
            return "{\"transactionId\":" + JsonUtil.quote(tx.getId())
                    + ",\"credited\":" + tx.getAmount()
                    + ",\"message\":" + JsonUtil.quote(tx.getDescription()) + "}";
        }));
        server.createContext("/api/cards/redeem", exchange -> handleAction(exchange, "POST", body -> {
            Transaction tx = service.redeemReward(body.get("qrOrCardId"), body.get("rewardId"));
            return "{\"transactionId\":" + JsonUtil.quote(tx.getId())
                    + ",\"message\":" + JsonUtil.quote(tx.getDescription()) + "}";
        }));

        server.setExecutor(null);
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    @FunctionalInterface
    private interface ApiAction {
        String execute(Map<String, String> body) throws StampdException;
    }

    private void handleRoot(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "application/json; charset=utf-8", "{\"error\":\"Méthode non autorisée\"}");
            return;
        }
        Path indexPath = webRoot.resolve("index.html");
        if (!Files.exists(indexPath)) {
            sendResponse(exchange, 404, "text/plain; charset=utf-8", "index.html introuvable");
            return;
        }
        byte[] bytes = Files.readAllBytes(indexPath);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void handleState(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "application/json; charset=utf-8", "{\"error\":\"Méthode non autorisée\"}");
            return;
        }
        sendResponse(exchange, 200, "application/json; charset=utf-8", buildStateJson());
    }

    private void handleQr(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getRawQuery();
        String code = "STAMPD";
        if (query != null) {
            for (String param : query.split("&")) {
                String[] kv = param.split("=", 2);
                if (kv.length == 2 && "code".equals(kv[0])) {
                    code = URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
                }
            }
        }
        String svg = QrCodeGenerator.toSvg(code, 7);
        sendResponse(exchange, 200, "image/svg+xml; charset=utf-8", svg);
    }

    private void handleAction(HttpExchange exchange, String expectedMethod, ApiAction action) throws IOException {
        if (!expectedMethod.equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "application/json; charset=utf-8", "{\"error\":\"Méthode non autorisée\"}");
            return;
        }
        try {
            String rawBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> parsed = JsonUtil.parseFlatObject(rawBody);
            String json = action.execute(parsed);
            sendResponse(exchange, 200, "application/json; charset=utf-8", json);
        } catch (StampdException e) {
            sendResponse(exchange, e.getHttpStatus(), "application/json; charset=utf-8",
                    "{\"error\":" + JsonUtil.quote(e.getMessage()) + "}");
        } catch (Exception e) {
            sendResponse(exchange, 500, "application/json; charset=utf-8",
                    "{\"error\":" + JsonUtil.quote("Erreur interne : " + e.getMessage()) + "}");
        }
    }

    private CardType parseCardType(String raw) throws InvalidInputException {
        if (raw == null || raw.isBlank()) {
            throw new InvalidInputException("Veuillez choisir un type de carte (STAMPS ou POINTS).");
        }
        try {
            return CardType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidInputException("Type de carte inconnu : " + raw);
        }
    }

    private int parsePositiveInt(String raw, String errorMsg) throws InvalidInputException {
        try {
            int value = Integer.parseInt(raw == null ? "" : raw.trim());
            if (value <= 0) {
                throw new InvalidInputException(errorMsg);
            }
            return value;
        } catch (NumberFormatException e) {
            throw new InvalidInputException(errorMsg);
        }
    }

    private int parseOptionalInt(String raw, int fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private String buildStateJson() {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("{");

        // Establishments + Rewards
        sb.append("\"establishments\":[");
        List<Establishment> ests = service.listEstablishments();
        for (int i = 0; i < ests.size(); i++) {
            if (i > 0) sb.append(',');
            Establishment e = ests.get(i);
            sb.append("{\"id\":").append(JsonUtil.quote(e.getId()))
                    .append(",\"name\":").append(JsonUtil.quote(e.getName()))
                    .append(",\"category\":").append(JsonUtil.quote(e.getCategory()))
                    .append(",\"city\":").append(JsonUtil.quote(e.getCity()))
                    .append(",\"rewards\":[");
            List<Reward> rewards = e.getRewards();
            for (int r = 0; r < rewards.size(); r++) {
                if (r > 0) sb.append(',');
                Reward rw = rewards.get(r);
                sb.append("{\"id\":").append(JsonUtil.quote(rw.getId()))
                        .append(",\"title\":").append(JsonUtil.quote(rw.getTitle()))
                        .append(",\"cost\":").append(rw.getCost())
                        .append(",\"requiredCardType\":").append(JsonUtil.quote(rw.getRequiredCardType().name()))
                        .append('}');
            }
            sb.append("]}");
        }
        sb.append("],");

        // Customers
        sb.append("\"customers\":[");
        List<Customer> customers = service.listCustomers();
        for (int i = 0; i < customers.size(); i++) {
            if (i > 0) sb.append(',');
            Customer c = customers.get(i);
            sb.append("{\"id\":").append(JsonUtil.quote(c.getId()))
                    .append(",\"fullName\":").append(JsonUtil.quote(c.getFullName()))
                    .append(",\"phone\":").append(JsonUtil.quote(c.getPhone()))
                    .append(",\"email\":").append(JsonUtil.quote(c.getEmail()))
                    .append('}');
        }
        sb.append("],");

        // Cards
        sb.append("\"cards\":[");
        List<LoyaltyCard> cards = service.listCards();
        for (int i = 0; i < cards.size(); i++) {
            if (i > 0) sb.append(',');
            LoyaltyCard card = cards.get(i);
            String customerName = findCustomerName(card.getCustomerId());
            String estName = findEstName(card.getEstablishmentId());
            int ruleParam = (card instanceof StampCard sc)
                    ? sc.getStampsGoal()
                    : ((PointsCard) card).getPointsPerDinar();

            sb.append("{\"id\":").append(JsonUtil.quote(card.getId()))
                    .append(",\"qrToken\":").append(JsonUtil.quote(card.getQrToken()))
                    .append(",\"customerId\":").append(JsonUtil.quote(card.getCustomerId()))
                    .append(",\"customerName\":").append(JsonUtil.quote(customerName))
                    .append(",\"establishmentId\":").append(JsonUtil.quote(card.getEstablishmentId()))
                    .append(",\"establishmentName\":").append(JsonUtil.quote(estName))
                    .append(",\"cardType\":").append(JsonUtil.quote(card.getCardType().name()))
                    .append(",\"unitLabel\":").append(JsonUtil.quote(card.getUnitLabel()))
                    .append(",\"balance\":").append(card.getBalance())
                    .append(",\"ruleParam\":").append(ruleParam)
                    .append(",\"transactions\":[");
            List<Transaction> txs = card.getTransactions();
            for (int t = txs.size() - 1; t >= 0; t--) {
                if (t < txs.size() - 1) sb.append(',');
                appendTx(sb, txs.get(t));
            }
            sb.append("]}");
        }
        sb.append("],");

        // Recent global transactions
        sb.append("\"transactions\":[");
        List<Transaction> allTx = service.listTransactions();
        Collections.reverse(allTx);
        for (int i = 0; i < Math.min(allTx.size(), 25); i++) {
            if (i > 0) sb.append(',');
            appendTx(sb, allTx.get(i));
        }
        sb.append("]}");
        return sb.toString();
    }

    private void appendTx(StringBuilder sb, Transaction tx) {
        sb.append("{\"id\":").append(JsonUtil.quote(tx.getId()))
                .append(",\"cardId\":").append(JsonUtil.quote(tx.getCardId()))
                .append(",\"type\":").append(JsonUtil.quote(tx.getType().name()))
                .append(",\"amount\":").append(tx.getAmount())
                .append(",\"description\":").append(JsonUtil.quote(tx.getDescription()))
                .append(",\"timestamp\":").append(JsonUtil.quote(tx.getTimestamp()))
                .append('}');
    }

    private String findCustomerName(String id) {
        try {
            return service.getCustomer(id).getFullName();
        } catch (StampdException e) {
            return id;
        }
    }

    private String findEstName(String id) {
        try {
            return service.getEstablishment(id).getName();
        } catch (StampdException e) {
            return id;
        }
    }

    private void sendResponse(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
