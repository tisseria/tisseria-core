package com.tisseria.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Mailbox {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Pattern CODE = Pattern.compile("(?<!\\d)(\\d{6})(?!\\d)");
  private static final Pattern TAGS = Pattern.compile("<[^>]+>");
  private static final int ATTEMPTS = 20;
  private static final Duration PAUSE = Duration.ofMillis(500);

  private Mailbox() {
  }

  public static String code(String mailUrl, String flociUrl, String recipient, Number sinceEpochMs) {
    if (recipient == null || recipient.isBlank()) {
      throw new IllegalStateException("Destinataire absent : l'étape mail suit un login");
    }
    Instant since = Instant.ofEpochMilli(sinceEpochMs.longValue()).minusSeconds(2);
    HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
      String found = mailpit(http, mailUrl, recipient, since);
      if (found == null) {
        found = floci(http, flociUrl, recipient, since);
      }
      if (found != null) {
        return found;
      }
      sleep();
    }
    throw new IllegalStateException("Aucun code pour " + recipient + " dans Mailpit ou Floci SES");
  }

  public static String extractCode(String text) {
    if (text == null || text.isBlank()) {
      return null;
    }
    String plain = TAGS.matcher(text).replaceAll(" ");
    Matcher matcher = CODE.matcher(plain);
    return matcher.find() ? matcher.group(1) : null;
  }

  static String codeFromMailpitMessage(String json, String recipient, Instant since) {
    try {
      return fromMailpitMessage(JSON.readTree(json), recipient, since);
    } catch (IOException exception) {
      return null;
    }
  }

  static String codeFromFloci(String json, String recipient, Instant since) {
    try {
      return newest(messages(JSON.readTree(json)), recipient, since);
    } catch (IOException exception) {
      return null;
    }
  }

  private static String mailpit(HttpClient http, String mailUrl, String recipient, Instant since) {
    String query = URLEncoder.encode("to:" + recipient, StandardCharsets.UTF_8);
    JsonNode search = get(http, mailUrl, "/api/v1/search?query=" + query);
    if (search == null) {
      return null;
    }
    String newest = null;
    for (JsonNode summary : messages(search)) {
      String id = text(summary, "ID");
      if (id == null) {
        continue;
      }
      JsonNode message = get(http, mailUrl, "/api/v1/message/" + URLEncoder.encode(id, StandardCharsets.UTF_8));
      String code = message == null ? null : fromMailpitMessage(message, recipient, since);
      if (code != null) {
        newest = code;
      }
    }
    return newest;
  }

  private static String floci(HttpClient http, String flociUrl, String recipient, Instant since) {
    JsonNode body = get(http, flociUrl, "/_aws/ses");
    if (body == null) {
      return null;
    }
    return newest(messages(body), recipient, since);
  }

  private static String fromMailpitMessage(JsonNode message, String recipient, Instant since) {
    if (!addressedTo(message.path("To"), recipient) || when(message).isBefore(since)) {
      return null;
    }
    return extractCode(text(message, "Subject") + "\n" + text(message, "Text") + "\n" + text(message, "HTML") + "\n" + text(message, "Snippet"));
  }

  private static String newest(Iterable<JsonNode> messages, String recipient, Instant since) {
    String code = null;
    for (JsonNode message : messages) {
      if (!addressedTo(message.path("Destination").path("ToAddresses"), recipient) || when(message).isBefore(since)) {
        continue;
      }
      String found = extractCode(flociText(message));
      if (found != null) {
        code = found;
      }
    }
    return code;
  }

  private static String flociText(JsonNode message) {
    JsonNode body = message.path("Body");
    return text(message, "Subject") + "\n"
        + text(body, "text_part") + "\n"
        + text(body, "html_part") + "\n"
        + text(body.path("Text"), "Data") + "\n"
        + text(body.path("Html"), "Data");
  }

  private static boolean addressedTo(JsonNode addresses, String recipient) {
    if (addresses.isTextual()) {
      return recipient.equalsIgnoreCase(addresses.asText());
    }
    for (JsonNode address : addresses) {
      String value = address.isTextual() ? address.asText() : text(address, "Address");
      if (recipient.equalsIgnoreCase(value)) {
        return true;
      }
    }
    return false;
  }

  private static Instant when(JsonNode message) {
    for (String field : List.of("Timestamp", "Created", "timestamp")) {
      String value = text(message, field);
      if (value == null) {
        continue;
      }
      try {
        return Instant.parse(value);
      } catch (DateTimeParseException ignored) {
        try {
          return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException again) {
          return Instant.EPOCH;
        }
      }
    }
    return Instant.EPOCH;
  }

  private static List<JsonNode> messages(JsonNode body) {
    JsonNode messages = body.isArray() ? body : body.path("messages");
    List<JsonNode> list = new ArrayList<>();
    messages.forEach(list::add);
    return list;
  }

  private static JsonNode get(HttpClient http, String base, String pathAndQuery) {
    if (base == null || base.isBlank()) {
      return null;
    }
    String trimmed = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    HttpRequest request = HttpRequest.newBuilder(URI.create(trimmed + pathAndQuery))
        .timeout(Duration.ofSeconds(3))
        .GET()
        .build();
    try {
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200 || response.body() == null || response.body().isBlank()) {
        return null;
      }
      return JSON.readTree(response.body());
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      return null;
    } catch (IOException exception) {
      return null;
    }
  }

  private static String text(JsonNode node, String field) {
    if (node == null || node.isMissingNode()) {
      return "";
    }
    JsonNode value = node.get(field);
    return value != null && value.isTextual() ? value.asText() : "";
  }

  private static void sleep() {
    try {
      Thread.sleep(PAUSE.toMillis());
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
    }
  }
}
