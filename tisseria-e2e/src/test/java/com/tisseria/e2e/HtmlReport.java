package com.tisseria.e2e;

import com.intuit.karate.Results;
import com.intuit.karate.core.ScenarioResult;
import com.intuit.karate.core.Tag;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class HtmlReport {

  private HtmlReport() {
  }

  static void write(Results results, Path file) throws IOException {
    List<ScenarioResult> played = results.getScenarioResults()
        .filter(result -> !result.getScenario().isSetup())
        .toList();
    long failed = played.stream().filter(ScenarioResult::isFailed).count();
    StringBuilder html = new StringBuilder();
    html.append("""
        <!DOCTYPE html>
        <html lang="fr">
        <head>
        <meta charset="utf-8">
        <title>E2E Tisseria</title>
        <style>
          body { font-family: sans-serif; margin: 2rem; color: #1a1a1a; }
          table { border-collapse: collapse; width: 100%; }
          th, td { text-align: left; padding: 0.45rem 0.6rem; border-bottom: 1px solid #ddd; }
          .ok { color: #0a7a32; }
          .ko { color: #a32020; }
        </style>
        </head>
        <body>
        <h1>E2E</h1>
        """);
    html.append("<p>")
        .append(played.size())
        .append(" joués, ")
        .append(played.size() - failed)
        .append(" réussis, ")
        .append(failed)
        .append(" échoués.</p>\n");
    html.append("""
        <table>
        <thead><tr><th>Test</th><th>Profil</th><th>Statut</th></tr></thead>
        <tbody>
        """);
    for (ScenarioResult result : played) {
      boolean ok = !result.isFailed();
      html.append("<tr><td>")
          .append(escape(result.getScenario().getName()))
          .append("</td><td>")
          .append(escape(profiles(result)))
          .append("</td><td class=\"")
          .append(ok ? "ok" : "ko")
          .append("\">")
          .append(ok ? "réussi" : "échoué")
          .append("</td></tr>\n");
    }
    html.append("""
        </tbody>
        </table>
        <p><a href="karate-summary.html">Détail Karate</a></p>
        </body>
        </html>
        """);
    Files.createDirectories(file.getParent());
    Files.writeString(file, html.toString(), StandardCharsets.UTF_8);
  }

  private static String profiles(ScenarioResult result) {
    List<String> names = new ArrayList<>();
    for (Tag tag : result.getScenario().getTagsEffective()) {
      String name = tag.getName();
      if (name.startsWith("@")) {
        name = name.substring(1);
      }
      if (name.isBlank() || "ignore".equals(name) || "setup".equals(name)) {
        continue;
      }
      names.add(name);
    }
    return String.join(", ", names);
  }

  private static String escape(String value) {
    return value.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;");
  }
}
