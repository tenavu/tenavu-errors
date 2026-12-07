/*
 * The minimal event against the contract's log-event schema, and the attribute vectors.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.tenavu.errors.internal.mask.AttributeMasking;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class ErrorEventTest {

  private static JsonNode event(Map<String, String> properties, String errorType, int status, boolean http) {
    return Contract.validEvent(ErrorEvent.line(Failures.settings(properties), new ErrorEvent.Fields("c-1", errorType,
        new ErrorEvent.Place("orders/processors/0", "app.xml", 12), "urn:tenavu:problem:internal", null, status,
        http), Instant.parse("2026-12-07T10:00:00Z")));
  }

  @Test
  @DisplayName("Error type that looks like a secret")
  void errorTypeThatLooksLikeASecret() {
    JsonNode event = event(Map.of(), "TOKEN:EXPIRED", 500, true);
    assertFalse(event.has("error.type"));
    assertEquals("[\"error.type\"]", event.get("tenavu.masked_fields").toString());
  }

  @Test
  @DisplayName("Nothing else: the envelope and the fields of section 3, no version or layer when unset")
  void envelope() {
    List<String> keys = new ArrayList<>();
    event(Map.of(), "HTTP:TIMEOUT", 504, false).fieldNames().forEachRemaining(keys::add);
    assertEquals(List.of("timestamp", "severity_text", "severity_number", "body", "service.name",
        "deployment.environment.name", "tenavu.contract.version", "tenavu.correlation_id", "tenavu.trace_point",
        "error.type", "tenavu.component.path", "code.file.path", "code.line.number", "tenavu.problem.type"), keys);
    JsonNode full = event(Map.of(Settings.VERSION, "1.2.3", Settings.LAYER, "system"), "HTTP:TIMEOUT", 404, true);
    assertEquals("1.2.3", full.get("service.version").asText());
    assertEquals("system", full.get("tenavu.api.layer").asText());
    assertEquals("WARN", full.get("severity_text").asText());
    assertEquals(404, full.get("http.response.status_code").asInt());
  }

  @TestFactory
  @DisplayName("Attribute vectors that need no policy")
  Stream<DynamicTest> attributeVectors() {
    List<JsonNode> cases = Contract.cases("masking/attributes.json").stream()
        .filter(vector -> !vector.has("policy") && vector.get("input").has("attributes"))
        .toList();
    assertTrue(cases.size() >= 14, "vectors found: " + cases.size());
    return cases.stream().map(vector -> DynamicTest.dynamicTest(vector.get("id").asText(), () -> {
      @SuppressWarnings("unchecked")
      Map<String, Object> attributes =
          Contract.JSON.convertValue(vector.get("input").get("attributes"), LinkedHashMap.class);
      AttributeMasking.Masked masked = AttributeMasking.mask(attributes);
      assertEquals(vector.get("expected").get("attributes"), Contract.json(Json.write(masked.attributes())));
      List<String> expected = new ArrayList<>();
      vector.get("expected").get("masked_fields").forEach(path -> expected.add(path.asText()));
      assertEquals(new HashSet<>(expected), new HashSet<>(masked.paths()));
    }));
  }
}
