/*
 * "Secret in the message" and the floor vectors that depend only on floor detectors, each run as
 * the description of the application's own raise-error.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class FloorVectorsTest {

  /** Cases that need more than the floor detectors over one string, and why. */
  private static final Set<String> NOT_OF_THE_MESSAGE = Set.of(
      // Floor names of fields.
      "floor-secret-names-removed", "floor-allow-does-not-exempt-floor", "floor-cvv-removed",
      "floor-names-complete", "floor-cannot-be-lowered", "floor-company-cannot-be-lowered",
      "floor-name-folding-ascii",
      // A number, a key.
      "floor-pan-json-number", "floor-pan-as-key",
      // A policy's action; neutral detectors (IBAN and phone).
      "floor-pci-class-redact-limits-detector", "floor-touching-spans-stay-apart");

  private static String detail(String message) {
    Failure failure = new Failure("ORDERS", "CLOSED", null, null, () -> null, message, List.of(), List.of());
    ErrorHandling.Result result = new ErrorHandling(Failures.settings(Map.of()), ErrorTable.empty(),
        new RecordingLogger(false), new RecordingLogger(false))
        .handle(() -> failure, () -> ErrorHandling.Origin.UNKNOWN, "c-1", true, List::of);
    return Contract.validProblem(result.body()).get("detail").asText();
  }

  @TestFactory
  @DisplayName("Floor vectors as a raise-error message")
  Stream<DynamicTest> floorVectors() {
    List<DynamicTest> tests = new ArrayList<>();
    for (JsonNode vector : Contract.cases("masking/floor.json")) {
      String id = vector.get("id").asText();
      if (NOT_OF_THE_MESSAGE.contains(id)) {
        continue;
      }
      String where = vector.get("input").has("content") ? "content" : "attributes";
      vector.get("input").get(where).fields().forEachRemaining(field -> {
        String input = field.getValue().asText();
        String expected = vector.get("expected").get(where).get(field.getKey()).asText();
        tests.add(DynamicTest.dynamicTest(id + " " + field.getKey(),
            () -> assertEquals(expected, detail(input))));
      });
    }
    assertEquals(44, tests.size(), "the cases this test runs");
    return tests.stream();
  }

  @Test
  @DisplayName("Secret in the message")
  void secretInTheMessage() {
    String detail = detail("The order is closed, sent Bearer abcDEF123456.token");
    assertEquals("The order is closed, sent [REDACTED]", detail);
    assertFalse(detail.contains("abcDEF"));
  }

  @Test
  @DisplayName("Secret in the message: only the floor runs, so an address stays")
  void onlyTheFloor() {
    assertEquals("Ask ops@example.com", detail("Ask ops@example.com"));
  }
}
