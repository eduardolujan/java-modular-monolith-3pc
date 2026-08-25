package com.eduardolujan.threepc.bootstrap;

import com.eduardolujan.threepc.orders.infrastructure.PostgresOrderParticipant;
import com.eduardolujan.threepc.payments.infrastructure.PostgresPaymentParticipant;
import com.eduardolujan.threepc.shared.protocol.ProtocolResult;
import com.eduardolujan.threepc.shared.protocol.ThreePhaseCommitCoordinator;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Composition root for the modular-monolith 3PC protocol demonstrator. */
public final class ThreePcApplication {
  private ThreePcApplication() {}

  public static void main(String[] args) throws IOException {
    PostgresOrderParticipant orders =
        new PostgresOrderParticipant(
            environment("ORDERS_DB_URL", "jdbc:postgresql://localhost:5433/orders"),
            environment("ORDERS_DB_USER", "orders"),
            environment("ORDERS_DB_PASSWORD", "orders"));
    PostgresPaymentParticipant payments =
        new PostgresPaymentParticipant(
            environment("PAYMENTS_DB_URL", "jdbc:postgresql://localhost:5434/payments"),
            environment("PAYMENTS_DB_USER", "payments"),
            environment("PAYMENTS_DB_PASSWORD", "payments"));
    int port = Integer.parseInt(environment("HTTP_PORT", "8081"));
    HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
    server.createContext("/orders", exchange -> createOrder(exchange, orders, payments));
    server.start();
    System.out.printf("3PC demo listening on http://localhost:%d/orders%n", port);
  }

  private static void createOrder(
      HttpExchange exchange, PostgresOrderParticipant orders, PostgresPaymentParticipant payments)
      throws IOException {
    if (!"POST".equals(exchange.getRequestMethod())) {
      respond(exchange, 405, "{\"error\":\"POST required\"}");
      return;
    }
    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    if (!body.contains("customerId") || !body.contains("amount")) {
      respond(exchange, 400, "{\"error\":\"customerId and amount are required\"}");
      return;
    }
    String orderId = "ord-" + UUID.randomUUID();
    String paymentId = "pay-" + UUID.randomUUID();
    String failure = exchange.getRequestHeaders().getFirst("X-Demo-Failure");
    orders.stage(orderId, valueOf(body, "customerId"));
    payments.stage(paymentId, valueOf(body, "amount"), failure);
    ProtocolResult result = new ThreePhaseCommitCoordinator().commit(List.of(orders, payments));
    int status = result.outcome() == ProtocolResult.Outcome.COMMITTED ? 201 : 409;
    String events =
        result.events().stream()
            .map(event -> "\"" + event.replace("\"", "\\\"") + "\"")
            .reduce((a, b) -> a + "," + b)
            .orElse("");
    respond(
        exchange,
        status,
        "{\"transactionId\":\""
            + result.transactionId()
            + "\",\"orderId\":\""
            + orderId
            + "\",\"paymentId\":\""
            + paymentId
            + "\",\"outcome\":\""
            + result.outcome()
            + "\",\"events\":["
            + events
            + "]}");
  }

  private static String environment(String name, String defaultValue) {
    return System.getenv().getOrDefault(name, defaultValue);
  }

  private static String valueOf(String json, String key) {
    Pattern field =
        Pattern.compile(
            "\\\"" + Pattern.quote(key) + "\\\"\\s*:\\s*(?:\\\"([^\\\"]*)\\\"|([^,}\\s]+))");
    Matcher match = field.matcher(json);
    if (!match.find()) return "";
    return match.group(1) != null ? match.group(1) : match.group(2);
  }

  private static void respond(HttpExchange exchange, int status, String json) throws IOException {
    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().set("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, bytes.length);
    exchange.getResponseBody().write(bytes);
    exchange.close();
  }
}
