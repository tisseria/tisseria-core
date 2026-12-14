package com.tisseria.e2e;

import com.intuit.karate.Results;
import com.intuit.karate.Runner;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReplayIT {

  @Test
  void replay() throws Exception {
    Runner.Builder<?> builder = Runner.path("classpath:com/tisseria/e2e")
        .outputHtmlReport(true)
        .reportDir("target/karate-reports");
    String profile = System.getProperty("e2e.profile", "").trim();
    if (!profile.isEmpty()) {
      String tags = Arrays.stream(profile.split(","))
          .map(String::trim)
          .filter(name -> !name.isEmpty())
          .map(name -> "@" + name)
          .collect(Collectors.joining(","));
      builder.tags(tags, "~@ignore");
    }
    Results results = builder.parallel(1);
    HtmlReport.write(results, Path.of("target", "karate-reports", "e2e-report.html"));
    if (!profile.isEmpty() && results.getScenariosTotal() == 0) {
      throw new AssertionError("aucun scénario pour le profil " + profile);
    }
    assertEquals(0, results.getFailCount(), results.getErrorMessages());
  }
}
