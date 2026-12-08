/*
 * The XML the README gives an application is the XML MUnit runs (test-globals.xml), so the page
 * cannot drift from what works.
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
  @DisplayName("The README shows the import, the configuration and the listener block that MUnit runs")
  void snippets() throws IOException {
    String readme = squeezed("README.md");
    String run = squeezed("src/test/munit/test-globals.xml");
    Matcher block = Pattern.compile("<http:error-response .*?</http:error-response>").matcher(run);
    assertTrue(block.find(), "no listener block in test-globals.xml");
    for (String shown : List.of(block.group(), "<import file=\"tenavu/errors.xml\"/>",
        "<configuration defaultErrorHandler-ref=\"tenavu-errors\"/>")) {
      assertTrue(run.contains(shown), "MUnit does not run: " + shown);
      assertTrue(readme.contains(shown), "not in the README: " + shown);
    }
  }

  @Test
  @DisplayName("The README shows the composite reading that MUnit runs")
  void compositeSnippet() throws IOException {
    String run = squeezed("src/test/munit/composite-test-suite.xml");
    Matcher flow = Pattern.compile("<sub-flow name=\"composite-readme\"> (.*?) </sub-flow>").matcher(run);
    assertTrue(flow.find(), "no composite-readme flow");
    assertTrue(squeezed("README.md").contains(flow.group(1).replaceAll("\\s+", " ")), "not in the README");
  }
}
