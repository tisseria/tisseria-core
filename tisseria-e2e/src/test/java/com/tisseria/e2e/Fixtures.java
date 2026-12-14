package com.tisseria.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class Fixtures {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Pattern DURATION = Pattern.compile("(\\d+)(ms|s|m)");

  private Fixtures() {
  }

  public static List<Map<String, String>> list(String directory) throws IOException {
    Path dir = Path.of(directory);
    if (!Files.isDirectory(dir)) {
      throw new IllegalStateException("Dossier de fixtures introuvable: " + dir.toAbsolutePath());
    }
    List<Map<String, String>> rows = new ArrayList<>();
    try (Stream<Path> files = Files.list(dir)) {
      files.filter(path -> path.getFileName().toString().endsWith(".json"))
          .sorted()
          .forEach(path -> rows.add(row(path)));
    }
    return rows;
  }

  public static long millis(String duration) {
    if (duration == null) {
      throw new IllegalArgumentException("durée absente");
    }
    Matcher matcher = DURATION.matcher(duration.trim());
    if (!matcher.matches()) {
      throw new IllegalArgumentException("durée illisible: " + duration);
    }
    long amount = Long.parseLong(matcher.group(1));
    return switch (matcher.group(2)) {
      case "ms" -> amount;
      case "s" -> amount * 1000;
      case "m" -> amount * 60_000;
      default -> throw new IllegalArgumentException("durée illisible: " + duration);
    };
  }

  public static void pause(String duration) throws InterruptedException {
    Thread.sleep(millis(duration));
  }

  public static boolean wants(Object secrets, String name) {
    if (!(secrets instanceof Iterable<?> items)) {
      return false;
    }
    for (Object item : items) {
      if (name.equals(String.valueOf(item))) {
        return true;
      }
    }
    return false;
  }

  private static Map<String, String> row(Path path) {
    String fileName = path.getFileName().toString();
    String name = fileName.substring(0, fileName.length() - ".json".length());
    try {
      JsonNode root = JSON.readTree(path.toFile());
      JsonNode declared = root.get("name");
      if (declared != null && declared.isTextual() && !declared.asText().isBlank()) {
        name = declared.asText();
      }
    } catch (IOException exception) {
      throw new IllegalStateException("fixture illisible: " + path, exception);
    }
    Map<String, String> row = new LinkedHashMap<>();
    row.put("name", name);
    row.put("path", path.toAbsolutePath().toString());
    return row;
  }
}
