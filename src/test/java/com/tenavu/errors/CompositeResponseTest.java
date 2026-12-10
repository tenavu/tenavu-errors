/*
 * The scenarios of specs/composite-response and the composite response vectors of tenavu-contract.
 * Every cause is validated inside a problem against the contract's schema.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;
import org.mule.runtime.extension.api.exception.ModuleException;

class CompositeResponseTest {

  @TempDir
  Path directory;

  private CompositeResult read(JsonNode rows, Object response) {
    ErrorTable table = rows == null ? ErrorTable.empty() : Failures.table(directory, rows);
    CompositeResult result = CompositeResponse.read(new Decision(Failures.settings(Map.of()), table), response);
    if (!result.getCauses().isEmpty()) {
      Map<String, Object> problem = new LinkedHashMap<>();
      problem.put("type", "urn:x");
      problem.put("title", "X");
      problem.put("status", 500);
      problem.put("correlationId", "c-1");
      problem.put("causes", result.getCauses());
      Contract.validProblem(Json.write(problem));
    }
    return result;
  }

  private static String response(String... items) {
    return "{\"compositeResponse\": [" + String.join(",", items) + "]}";
  }

  private static String item(String referenceId, int status, String body) {
    return "{\"referenceId\": " + referenceId + ", \"httpStatusCode\": " + status + ", \"body\": " + body + "}";
  }

  private static JsonNode causes(CompositeResult result) {
    return Contract.json(Json.write(result.getCauses()));
  }

  @TestFactory
  @DisplayName("Composite response vectors")
  Stream<DynamicTest> vectors() {
    List<JsonNode> cases = Contract.cases("errors/composite-response.json");
    assertTrue(cases.size() >= 10, "vectors found: " + cases.size());
    return cases.stream().map(vector -> DynamicTest.dynamicTest(vector.get("id").asText(), () -> check(vector)));
  }

  private void check(JsonNode vector) {
    JsonNode expected = vector.get("expected");
    CompositeResult result = read(vector.get("input").get("application_table"),
        vector.get("input").get("response").toString());
    assertEquals(expected.get("outcome").asText(), result.getOutcome());
    assertEquals(expected.get("failed_statuses").toString(), Json.write(result.getFailedStatuses()));
    assertEquals(expected.path("causes_omitted").asInt(0), result.getCausesOmitted());
    JsonNode causes = causes(result);
    assertEquals(expected.get("causes").size(), causes.size());
    for (int i = 0; i < causes.size(); i++) {
      JsonNode want = expected.get("causes").get(i);
      JsonNode cause = causes.get(i);
      assertEquals(want.get("status"), cause.get("status"));
      assertEquals("urn:tenavu:problem:" + want.get("slug").asText(), cause.get("type").asText());
      for (String member : List.of("code", "referenceId", "upstreamCode")) {
        assertEquals(want.get(member), cause.get(member), member);
      }
    }
  }

  @Test
  @DisplayName("All succeeded")
  void allSucceeded() {
    for (String body : List.of(response(item("\"a\"", 200, "{}"), item("\"b\"", 201, "{}"), item("\"c\"", 304, "null")),
        response())) {
      CompositeResult result = read(null, body);
      assertEquals("success", result.getOutcome());
      assertEquals(List.of(), result.getCauses());
      assertEquals(List.of(), result.getFailedStatuses());
      assertEquals(0, result.getCausesOmitted());
    }
  }

  @Test
  @DisplayName("Rolled back")
  void rolledBack() {
    assertEquals("partial", read(null, response(item("\"a\"", 400, "[]"), item("\"b\"", 400, "[]"))).getOutcome());
  }

  @Test
  @DisplayName("Table")
  void table() {
    CompositeResult result = read(null, response(item("\"create-order\"", 401, "[]")));
    JsonNode cause = causes(result).get(0);
    assertEquals(500, cause.get("status").asInt());
    assertEquals("urn:tenavu:problem:internal", cause.get("type").asText());
    assertEquals("UPSTREAM_AUTH", cause.get("code").asText());
    assertEquals("create-order", cause.get("referenceId").asText());
    assertEquals(List.of(401), result.getFailedStatuses());
  }

  @Test
  @DisplayName("Application row")
  void applicationRow() {
    JsonNode cause = causes(read(Contract.json(
        "{\"400\": {\"status\": 400, \"slug\": \"order-rejected\", \"title\": \"Order rejected\", \"code\": \"ORD-400\"}}"),
        response(item("\"a\"", 400, "[]")))).get(0);
    assertEquals("Order rejected", cause.get("title").asText());
    assertEquals("ORD-400", cause.get("code").asText());
  }

  @Test
  @DisplayName("Unusable referenceId")
  void unusableReferenceId() {
    assertFalse(causes(read(null, response(item("7", 400, "[]")))).get(0).has("referenceId"));
  }

  @Test
  @DisplayName("Secret as referenceId")
  void secretAsReferenceId() {
    CompositeResult result = read(null, response(item("\"Bearer abcdefghijklmnop123456\"", 400, "[]")));
    assertFalse(Json.write(result.getCauses()).contains("abcdefghijklmnop123456"));
  }

  @Test
  @DisplayName("Too many")
  void tooMany() {
    CompositeResult result = read(null, response(
        IntStream.range(0, 23).mapToObj(i -> item("\"r" + i + "\"", 400, "[]")).toArray(String[]::new)));
    assertEquals(20, result.getCauses().size());
    assertEquals(3, result.getCausesOmitted());
    assertEquals(23, result.getFailedStatuses().size());
  }

  @Test
  @DisplayName("Salesforce error")
  void salesforceError() {
    CompositeResult result = read(null, response(
        "{\"referenceId\": \"a\", \"httpStatusCode\": 400, \"httpHeaders\": {\"Retry-After\": \"77\"}, "
            + "\"body\": [{\"errorCode\": \"PROCESSING_HALTED\", \"message\": \"Jane Doe was not saved\"}]}"));
    String written = Json.write(result.getCauses());
    assertEquals("PROCESSING_HALTED", causes(result).get(0).get("upstreamCode").asText());
    assertFalse(written.contains("Jane"), written);
    assertFalse(written.contains("77"), written);
  }

  @Test
  @DisplayName("Not a code")
  void notACode() {
    for (String body : List.of("[{\"errorCode\": \"Jane Doe was not found\"}]", "{\"errorCode\": \"NOT_FOUND\"}")) {
      assertFalse(causes(read(null, response(item("\"a\"", 400, body)))).get(0).has("upstreamCode"), body);
    }
  }

  private static String whole(CompositeResult result) {
    return Json.write(Arrays.asList(result.getOutcome(), result.getCauses(), result.getCausesOmitted(),
        result.getFailedStatuses()));
  }

  @Test
  @DisplayName("Parsed response, bytes and a stream")
  void otherForms() {
    String text = response(item("\"a\"", 400, "[]"));
    byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
    Map<String, Object> parsed = Map.of("compositeResponse",
        List.of(Map.of("referenceId", "a", "httpStatusCode", 400, "body", List.of())));
    String expected = whole(read(null, text));
    for (Object form : List.of(parsed, bytes, new ByteArrayInputStream(bytes))) {
      assertEquals(expected, whole(read(null, form)));
    }
  }

  private ModuleException refused(Object response) {
    ModuleException error = assertThrows(ModuleException.class, () -> read(null, response));
    assertEquals(CompositeErrorType.INVALID_COMPOSITE, error.getType());
    return error;
  }

  @Test
  @DisplayName("Other body")
  void otherBody() {
    for (Object body : Arrays.asList("[{\"errorCode\": \"INVALID_SESSION_ID\"}]", "<html/>", "", null,
        "{\"compositeResponse\": {}}")) {
      refused(body);
    }
  }

  @Test
  @DisplayName("Broken item")
  void brokenItem() {
    for (String broken : List.of("{}", "5", "{\"httpStatusCode\": \"400\"}", "{\"httpStatusCode\": 400.5}",
        "{\"httpStatusCode\": 600}")) {
      refused(response(item("\"a\"", 400, "[]"), broken));
    }
  }

  @Test
  @DisplayName("No leak in the error")
  void noLeak() {
    for (Object body : List.of(response(item("\"a\"", 400, "[{\"message\": \"Jane Doe\"}]"), "{}"), "{\"Jane Doe")) {
      ModuleException error = refused(body);
      List<String> texts = new ArrayList<>();
      for (Throwable cause = error; cause != null; cause = cause.getCause()) {
        texts.add(String.valueOf(cause.getMessage()));
      }
      assertFalse(texts.stream().collect(Collectors.joining()).contains("Jane"), texts.toString());
    }
  }
}
