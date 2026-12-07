/*
 * The error vectors of tenavu-contract and the response scenarios of specs/error-response and
 * specs/error-handling. Every response is validated against the contract's problem schema.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.event.Level;

class ErrorVectorsTest {

  private static final String BASE = "https://api.acme.com/problems/";
  /** The two cases tenavu-contract 8d04537 adds; here until the pin moves past its merge. */
  private static final List<String> NEW_CASES = List.of("""
      {"id": "composite-no-retry-after", "input": {"error_type": "MULE:COMPOSITE_ROUTING", "children": [
        {"error_type": "HTTP:SERVICE_UNAVAILABLE", "response_status": 503, "response_headers": {"Retry-After": "10"}},
        {"error_type": "HTTP:SERVICE_UNAVAILABLE", "response_status": 503, "response_headers": {"Retry-After": "60"}}]},
       "expected": {"status": 503, "slug": "upstream-unavailable", "retry_after": null}}""", """
      {"id": "retry-after-malformed", "input": {"error_type": "HTTP:SERVICE_UNAVAILABLE",
        "response_status": 503, "response_headers": {"Retry-After": "soon"}},
       "expected": {"status": 503, "slug": "upstream-unavailable", "retry_after": null}}""", """
      {"id": "passup-invalid-member",
       "config": {"type_base": "https://api.acme.com/problems/", "trusted_type_bases": ["https://api.acme.com/problems/"]},
       "input": {"error_type": "HTTP:NOT_FOUND", "response_status": 404, "response_problem": {
         "type": "https://api.acme.com/problems/order-not-found", "title": "Order not found", "code": 42,
         "origin": "orders-sys-api"}},
       "expected": {"status": 404, "slug": "not-found", "type": "https://api.acme.com/problems/order-not-found",
         "body_from_below": true, "code": null, "origin": "orders-sys-api"}}""");

  @TempDir
  Path directory;

  private final RecordingLogger events = new RecordingLogger(false);
  private final RecordingLogger warnings = new RecordingLogger(false);

  private record Response(ErrorHandling.Result result, JsonNode body, Decision.Answer answer) {
  }

  private Response answer(Map<String, String> properties, JsonNode rows, Failure failure) {
    return answer(properties, rows, failure, List.of());
  }

  private Response answer(Map<String, String> properties, JsonNode rows, Failure failure,
      List<Map<String, Object>> applicationErrors) {
    Settings settings = Failures.settings(properties);
    ErrorTable table = rows == null ? ErrorTable.empty() : Failures.table(directory, rows);
    ErrorHandling.Result result = new ErrorHandling(settings, table, events, warnings)
        .handle(() -> failure, () -> ErrorHandling.Origin.UNKNOWN, "c-1", true, () -> applicationErrors);
    return new Response(result, Contract.validProblem(result.body()), new Decision(settings, table).decide(failure));
  }

  private static Map<String, String> trusting() {
    return Map.of(Settings.TYPE_BASE, BASE, Settings.TRUSTED, BASE);
  }

  @TestFactory
  @DisplayName("Vectors")
  Stream<DynamicTest> vectors() {
    List<JsonNode> cases = new ArrayList<>(Contract.cases("errors/default-table.json"));
    cases.addAll(Contract.cases("errors/override-and-passup.json"));
    assertTrue(cases.size() >= 55, "vectors found: " + cases.size());
    NEW_CASES.forEach(added -> cases.add(Contract.json(added)));
    return cases.stream().map(vector -> DynamicTest.dynamicTest(vector.get("id").asText(), () -> check(vector)));
  }

  private void check(JsonNode vector) {
    JsonNode config = vector.path("config");
    Map<String, String> properties = new HashMap<>();
    if (config.has("type_base")) {
      properties.put(Settings.TYPE_BASE, config.get("type_base").asText());
    }
    if (config.has("trusted_type_bases")) {
      List<String> bases = new ArrayList<>();
      config.get("trusted_type_bases").forEach(base -> bases.add(base.asText()));
      properties.put(Settings.TRUSTED, String.join(",", bases));
    }
    if (config.has("service_name")) {
      properties.put("app.name", config.get("service_name").asText());
    }
    JsonNode input = vector.get("input");
    JsonNode expected = vector.get("expected");
    Response response = answer(properties, config.get("application_table"), Failures.of(input));
    JsonNode body = response.body();
    assertEquals(expected.get("status").asInt(), response.result().status());
    assertEquals(expected.get("status").asInt(), body.get("status").asInt());
    assertEquals(expected.get("slug").asText(), response.answer().row().slug());
    assertEquals("c-1", body.get("correlationId").asText());
    boolean below = expected.path("body_from_below").asBoolean();
    if (below) {
      JsonNode lower = input.get("response_problem");
      for (String member : List.of("type", "title", "detail", "errors")) {
        assertEquals(lower.get(member), body.get(member), member);
      }
    } else {
      assertEquals(config.path("type_base").asText("urn:tenavu:problem:") + expected.get("slug").asText(),
          body.get("type").asText());
    }
    for (String member : List.of("type", "detail", "code", "origin")) {
      if (expected.has(member)) {
        if (expected.get(member).isNull()) {
          assertFalse(body.has(member), member);
        } else {
          assertEquals(expected.get(member), body.get(member), member);
        }
      }
    }
    if (expected.has("retry_after")) {
      assertEquals(expected.get("retry_after").isNull() ? null : expected.get("retry_after").asText(),
          response.result().headers().get("Retry-After"));
    }
    if (expected.has("causes")) {
      assertEquals(expected.get("causes").size(), body.get("causes").size());
      for (int i = 0; i < expected.get("causes").size(); i++) {
        JsonNode cause = body.get("causes").get(i);
        expected.get("causes").get(i).fields()
            .forEachRemaining(member -> assertEquals(member.getValue(), cause.get(member.getKey())));
      }
      assertEquals(expected.get("causes_omitted"), body.get("causes_omitted"));
    }
  }

  private static String composite(String... children) {
    return "{\"error_type\": \"MULE:COMPOSITE_ROUTING\", \"children\": [" + String.join(",", children) + "]}";
  }

  private static final String NOT_FOUND = "{\"error_type\": \"HTTP:NOT_FOUND\", \"response_status\": 404}";

  @Test
  @DisplayName("Same status")
  void sameStatus() {
    Failure failure = new Failure("MULE", "COMPOSITE_ROUTING", null, null, () -> null, null, List.of(),
        List.of(new Failure.Route(0, Failures.of(NOT_FOUND)), new Failure.Route(2, Failures.of(NOT_FOUND))));
    JsonNode body = answer(Map.of(), null, failure).body();
    assertEquals(404, body.get("status").asInt());
    assertEquals(2, body.get("causes").size());
    assertEquals(0, body.get("causes").get(0).get("route").asInt());
    assertEquals(2, body.get("causes").get(1).get("route").asInt());
  }

  @Test
  @DisplayName("Different statuses")
  void differentStatuses() {
    JsonNode body = answer(Map.of(), Contract.json("{\"ANY\": {\"status\": 500, \"slug\": \"unexpected\"}}"),
        Failures.of(composite(NOT_FOUND, "{\"error_type\": \"HTTP:TIMEOUT\"}"))).body();
    assertEquals("urn:tenavu:problem:unexpected", body.get("type").asText());
    assertEquals(404, body.get("causes").get(0).get("status").asInt());
    assertEquals(504, body.get("causes").get(1).get("status").asInt());
  }

  @Test
  @DisplayName("Too many")
  void tooMany() {
    String[] children = Stream.generate(() -> NOT_FOUND).limit(25).toArray(String[]::new);
    JsonNode body = answer(Map.of(), null, Failures.of(composite(children))).body();
    assertEquals(20, body.get("causes").size());
    assertEquals(5, body.get("causes_omitted").asInt());
  }

  private static String lowerConflict(String extra) {
    return """
        {"error_type": "HTTP:CONFLICT", "response_status": 409, "response_problem": {
          "type": "https://api.acme.com/problems/order-closed", "title": "Order closed",
          "detail": "Order A-1 is closed", "code": "SYS-9", "origin": "orders-sys-api"%s}}""".formatted(extra);
  }

  @Test
  @DisplayName("Trusted problem")
  void trustedProblem() {
    JsonNode body = answer(trusting(), null, Failures.of(lowerConflict(""))).body();
    assertEquals(BASE + "order-closed", body.get("type").asText());
    assertEquals("Order closed", body.get("title").asText());
    assertEquals("Order A-1 is closed", body.get("detail").asText());
    assertEquals("SYS-9", body.get("code").asText());
    assertEquals("orders-sys-api", body.get("origin").asText());
  }

  @Test
  @DisplayName("Untrusted problem")
  void untrustedProblem() {
    ErrorHandling.Result result = answer(Map.of(Settings.TRUSTED, "https://other.example/"), null,
        Failures.of(lowerConflict(""))).result();
    for (String lower : List.of("api.acme.com", "Order closed", "A-1", "SYS-9", "orders-sys-api")) {
      assertFalse(result.body().contains(lower), lower);
    }
  }

  @Test
  @DisplayName("Invalid lower member")
  void invalidLowerMember() {
    String cause = "{\"type\": \"urn:x\", \"title\": \"X\", \"status\": 409}";
    String causes = String.join(",", Stream.generate(() -> cause).limit(25).toList());
    JsonNode body = answer(trusting(), null,
        Failures.of(lowerConflict(", \"causes\": [" + causes + "], \"causes_omitted\": 3"))).body();
    assertFalse(body.has("causes"));
    assertFalse(body.has("causes_omitted"));
    assertEquals("Order closed", body.get("title").asText());
    assertEquals("SYS-9", body.get("code").asText());
  }

  @Test
  @DisplayName("Invalid lower member: errors and causes are judged whole, and an invalid type passes nothing")
  void invalidMembers() {
    JsonNode body = answer(trusting(), null, Failures.of(
        lowerConflict(", \"errors\": [{\"detail\": \"a\"}, {\"detail\": \"b\", \"field\": \"x\"}]"))).body();
    assertFalse(body.has("errors"));
    JsonNode other = answer(trusting(), null, Failures.of("""
        {"response_status": 409, "response_problem": {"type": 5, "code": "SYS-9"}}""")).body();
    assertEquals("urn:tenavu:problem:conflict", other.get("type").asText().replace(BASE, "urn:tenavu:problem:"));
    assertFalse(other.has("code"));
  }

  @Test
  @DisplayName("Composite")
  void compositeSendsNoRetryAfter() {
    String route = "{\"response_status\": 503, \"response_headers\": {\"Retry-After\": \"%s\"}}";
    ErrorHandling.Result result = answer(Map.of(), null,
        Failures.of(composite(route.formatted("10"), route.formatted("60")))).result();
    assertEquals(503, result.status());
    assertEquals(Map.of(), result.headers());
  }

  private static final String TOO_MANY = """
      {"error_type": "HTTP:TOO_MANY_REQUESTS", "response_status": 429, "response_headers": {"Retry-After": "30"}}""";

  @Test
  @DisplayName("Retry-After")
  void retryAfter() {
    ErrorHandling.Result result = answer(Map.of(), null, Failures.of(TOO_MANY)).result();
    assertEquals(503, result.status());
    assertEquals(Map.of("Retry-After", "30"), result.headers());
  }

  @Test
  @DisplayName("Other status")
  void otherStatus() {
    ErrorHandling.Result result = answer(Map.of(),
        Contract.json("{\"429\": {\"status\": 500, \"slug\": \"internal\"}}"), Failures.of(TOO_MANY)).result();
    assertEquals(500, result.status());
    assertEquals(Map.of(), result.headers());
  }

  @Test
  @DisplayName("Passed-up errors win")
  void passedUpErrorsWin() {
    List<Map<String, Object>> own = List.of(Map.of("detail", "mine"));
    JsonNode body = answer(trusting(), null,
        Failures.of(lowerConflict(", \"errors\": [{\"detail\": \"theirs\"}]")), own).body();
    assertEquals("[{\"detail\":\"theirs\"}]", body.get("errors").toString());
    assertEquals("mine", answer(trusting(), null, Failures.of(lowerConflict("")), own).body()
        .get("errors").get(0).get("detail").asText());
  }

  @Test
  @DisplayName("Handling breaks")
  void handlingBreaks() {
    String secret = "boom password=hunter2";
    ErrorHandling handling = new ErrorHandling(Failures.settings(Map.of()), failure -> {
      throw new IllegalStateException(secret);
    }, events, warnings);
    ErrorHandling.Result result = handling.handle(() -> Failures.of(NOT_FOUND),
        () -> new ErrorHandling.Origin("HTTP:NOT_FOUND", new Object(), null, ErrorEvent.Place.UNKNOWN),
        "c-1", true, () -> List.of());
    assertEquals(500, result.status());
    JsonNode body = Contract.validProblem(result.body());
    assertEquals("urn:tenavu:problem:internal", body.get("type").asText());
    assertEquals("Internal error", body.get("title").asText());
    assertEquals("The application could not complete the request. Report it with the correlationId.",
        body.get("detail").asText());
    assertEquals(1, events.messages.size());
    assertEquals(Level.ERROR, events.levels.get(0));
    assertEquals("urn:tenavu:problem:internal",
        Contract.validEvent(events.messages.get(0)).get("tenavu.problem.type").asText());
    assertEquals(1, warnings.messages.size());
    for (String text : List.of(result.body(), events.messages.get(0), warnings.messages.get(0))) {
      assertFalse(text.contains("boom"), text);
      assertFalse(text.contains("hunter2"), text);
    }
  }

  @Test
  @DisplayName("Unreadable body: a body that cannot be read passes nothing up")
  void unreadableBody() {
    Failure failure = new Failure("HTTP", "NOT_FOUND", 404, null, () -> null, null, List.of(), List.of());
    JsonNode body = answer(trusting(), null, failure).body();
    assertEquals(BASE + "not-found", body.get("type").asText());
    assertNull(body.get("code"));
  }
}
