package com.tisseria.e2e;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FixturesTest {

  @Test
  void readsIdentityFixtures() throws Exception {
    List<Map<String, String>> rows = Fixtures.list(Path.of("..", "tisseria-docs", "fixtures", "identity").toString());
    List<String> names = rows.stream().map(row -> row.get("name")).toList();
    assertTrue(names.contains("credentials-refused"));
    assertTrue(names.contains("challenge-email"));
    assertTrue(names.contains("challenge-expired"));
    assertEquals(6, names.size());
  }

  @Test
  void readsCatalogFixtures() throws Exception {
    List<Map<String, String>> rows = Fixtures.list(Path.of("..", "tisseria-docs", "fixtures", "catalog").toString());
    List<String> names = rows.stream().map(row -> row.get("name")).toList();
    assertTrue(names.contains("escalia-permissions-include-collaborators-create"));
    assertEquals(1, names.size());
  }

  @Test
  void readsDurations() {
    assertEquals(2_000, Fixtures.millis("2s"));
    assertEquals(180_000, Fixtures.millis("3m"));
    assertEquals(500, Fixtures.millis("500ms"));
  }

  @Test
  void readsASixDigitCode() {
    assertEquals("654321", Mailbox.extractCode("Votre code est 654321."));
    assertEquals("123456", Mailbox.extractCode("<p>123456</p>"));
    assertEquals("222333", Mailbox.extractCode("ref 1234567 code 222333"));
    assertNull(Mailbox.extractCode("aucun"));
  }

  @Test
  void readsTheNewestFlociMessageForTheRecipient() {
    String json = """
        {"messages":[
          {"Timestamp":"2099-01-01T00:00:00Z","Destination":{"ToAddresses":["marie@escalia.example"]},"Body":{"text_part":"code 111111"}},
          {"Timestamp":"2099-01-01T00:00:01Z","Destination":{"ToAddresses":["marie@escalia.example"]},"Body":{"html_part":"<b>222222</b>"}},
          {"Timestamp":"2099-01-01T00:00:02Z","Destination":{"ToAddresses":["autre@escalia.example"]},"Body":{"text_part":"333333"}}
        ]}
        """;
    assertEquals("222222", Mailbox.codeFromFloci(json, "marie@escalia.example", Instant.EPOCH));
  }

  @Test
  void ignoresAFlociMessageOlderThanTheLogin() {
    String json = """
        {"messages":[
          {"Timestamp":"2000-01-01T00:00:00Z","Destination":{"ToAddresses":["marie@escalia.example"]},"Body":{"text_part":"111111"}}
        ]}
        """;
    assertNull(Mailbox.codeFromFloci(json, "marie@escalia.example", Instant.parse("2099-01-01T00:00:00Z")));
  }

  @Test
  void readsAMailpitMessage() {
    String json = """
        {"ID":"1","To":[{"Address":"Marie@escalia.example"}],"Created":"2099-01-01T00:00:00Z","HTML":"<p>123456</p>"}
        """;
    assertEquals("123456", Mailbox.codeFromMailpitMessage(json, "marie@escalia.example", Instant.EPOCH));
  }
}
