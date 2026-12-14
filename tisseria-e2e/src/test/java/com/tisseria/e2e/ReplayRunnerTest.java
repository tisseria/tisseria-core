package com.tisseria.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.intuit.karate.Results;
import com.intuit.karate.Runner;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReplayRunnerTest {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void replaysALoginAndAnExpiredChallenge() throws Exception {
    AtomicReference<String> loginPassword = new AtomicReference<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/auth/login", exchange -> {
      JsonNode body = JSON.readTree(exchange.getRequestBody().readAllBytes());
      loginPassword.set(body.path("password").asText());
      send(exchange, 200, """
          {"status":"CHALLENGE_REQUIRED","challenge":{"id":"ch-1","type":"TOTP_MFA_REQUIRED"},"token":"secret-token"}
          """);
    });
    server.createContext("/auth/login/challenges/ch-1/respond", exchange -> {
      exchange.getRequestBody().readAllBytes();
      send(exchange, 410, "{}");
    });
    server.start();
    Path dir = Files.createTempDirectory("tisseria-e2e");
    Files.writeString(dir.resolve("challenge-expired.json"), """
        {
          "name": "challenge-expired",
          "steps": [
            {
              "secrets": ["password"],
              "request": {
                "method": "POST",
                "path": "/auth/login",
                "body": { "username": "alice@tisseria.example", "productCode": "escalia" }
              },
              "status": 200,
              "response": { "status": "CHALLENGE_REQUIRED", "challenge": { "type": "TOTP_MFA_REQUIRED" } }
            },
            {
              "clock": "1ms",
              "request": {
                "method": "POST",
                "path": "/auth/login/challenges/{challengeId}/respond",
                "body": { "productCode": "escalia" }
              },
              "status": 410
            }
          ]
        }
        """);
    System.setProperty("e2e.baseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
    System.setProperty("e2e.fixtures", dir.toString());
    System.setProperty("e2e.password", "secret-test");
    try {
      Results results = Runner.path("classpath:com/tisseria/e2e/replay.feature").parallel(1);
      assertEquals(0, results.getFailCount(), results.getErrorMessages());
      assertEquals("secret-test", loginPassword.get());

      Path reportDir = dir.resolve("report");
      Results iam = Runner.path("classpath:com/tisseria/e2e/replay.feature")
          .tags("@iam", "~@ignore")
          .outputHtmlReport(true)
          .reportDir(reportDir.toString())
          .parallel(1);
      assertEquals(0, iam.getFailCount(), iam.getErrorMessages());
      assertTrue(iam.getScenariosTotal() >= 1);
      Path report = reportDir.resolve("e2e-report.html");
      HtmlReport.write(iam, report);
      String summary = Files.readString(report);
      assertTrue(summary.contains("challenge-expired"));
      assertTrue(summary.contains("réussi"));
      assertTrue(summary.contains("iam"));

      Results catalogOnIam = Runner.path("classpath:com/tisseria/e2e/replay.feature")
          .tags("@catalog")
          .parallel(1);
      assertEquals(0, catalogOnIam.getScenariosTotal());
    } finally {
      server.stop(0);
      System.clearProperty("e2e.baseUrl");
      System.clearProperty("e2e.fixtures");
      System.clearProperty("e2e.password");
    }
  }

  @Test
  void replaysEscaliaCatalogPermissions() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/api/v1/products/escalia/permissions", exchange -> {
      send(exchange, 200, """
          {"productCode":"escalia","catalogVersion":"1.0.7","permissions":[{"code":"collaborators-create","subModuleKey":"administration::collaborators"}]}
          """);
    });
    server.start();
    Path dir = Files.createTempDirectory("tisseria-e2e-catalog");
    Files.writeString(dir.resolve("escalia-permissions.json"), """
        {
          "name": "escalia-permissions-include-collaborators-create",
          "request": {
            "base": "catalog",
            "method": "GET",
            "path": "/api/v1/products/escalia/permissions"
          },
          "status": 200,
          "response": {
            "productCode": "escalia",
            "catalogVersion": "1.0.7",
            "permissions": [{ "code": "collaborators-create" }]
          }
        }
        """);
    System.setProperty("e2e.catalogUrl", "http://127.0.0.1:" + server.getAddress().getPort());
    System.setProperty("e2e.catalogFixtures", dir.toString());
    try {
      Results results = Runner.path("classpath:com/tisseria/e2e/catalog.feature")
          .tags("@catalog", "~@ignore")
          .parallel(1);
      assertEquals(0, results.getFailCount(), results.getErrorMessages());
      assertTrue(results.getScenariosTotal() >= 1);
    } finally {
      server.stop(0);
      System.clearProperty("e2e.catalogUrl");
      System.clearProperty("e2e.catalogFixtures");
    }
  }

  private static void send(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
    byte[] bytes = body.getBytes();
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, bytes.length);
    exchange.getResponseBody().write(bytes);
    exchange.close();
  }
}
