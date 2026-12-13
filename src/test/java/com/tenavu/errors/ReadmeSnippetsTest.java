/*
 * The XML the README gives an application is the one of the shipped handler and of the MUnit suites
 * (test-globals.xml), so the page cannot drift from what works.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReadmeSnippetsTest {

  private static String squeezed(String path) throws IOException {
    return Files.readString(Path.of(path)).replaceAll("\\s+", " ");
  }

  @Test
  @DisplayName("The README shows the steps of the shipped handler, and the configuration and the listener block that MUnit runs")
  void snippets() throws IOException {
    String readme = squeezed("README.md");
    String run = squeezed("src/test/munit/test-globals.xml");
    Matcher block = Pattern.compile("<http:error-response .*?</http:error-response>").matcher(run);
    assertTrue(block.find(), "no listener block in test-globals.xml");
    for (String shown : List.of(block.group(), "<configuration defaultErrorHandler-ref=\"tenavu-errors\"/>")) {
      assertTrue(run.contains(shown), "MUnit does not run: " + shown);
      assertTrue(readme.contains(shown), "not in the README: " + shown);
    }
    String shipped = squeezed("src/main/resources/tenavu/errors.xml");
    Matcher steps = Pattern.compile("<on-error-propagate name=\"tenavu-errors-on-error\"( .*?</on-error-propagate>)").matcher(shipped);
    assertTrue(steps.find(), "no handler in tenavu/errors.xml");
    String config = "<tenavu-errors:config name=\"tenavu-errors-config\"/>";
    assertTrue(shipped.contains(config), "not in tenavu/errors.xml: " + config);
    for (String shown : List.of(config,
        "<error-handler name=\"tenavu-errors\"> <on-error-propagate" + steps.group(1) + " </error-handler>")) {
      assertTrue(readme.contains(shown), "not in the README: " + shown);
    }
  }
}
