/*
 * Failures and handlings for the unit tests, from the same JSON shape as the contract's vectors.
 */
package com.tenavu.errors;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class Failures {

  private Failures() {
  }

  /** {@code node} is a vector's input: error_type, response_status, children, suppressed... */
  @SuppressWarnings("unchecked")
  static Failure of(JsonNode node) {
    String[] type = node.path("error_type").asText("MULE:UNKNOWN").split(":");
    Integer status = node.has("response_status") ? node.get("response_status").asInt() : null;
    String retryAfter = node.path("response_headers").has("Retry-After")
        ? node.path("response_headers").get("Retry-After").asText()
        : null;
    Map<String, Object> problem = node.has("response_problem")
        ? Contract.JSON.convertValue(node.get("response_problem"), Map.class)
        : null;
    List<Failure.Route> children = new ArrayList<>();
    node.path("children").forEach(child -> children.add(new Failure.Route(children.size(), of(child))));
    List<Failure> suppressed = node.has("suppressed") ? List.of(of(node.get("suppressed"))) : List.of();
    String message = node.has("raise_error_message") ? node.get("raise_error_message").asText() : null;
    return new Failure(type[0], type[1], status, retryAfter, () -> problem, message, suppressed, children);
  }

  static Failure of(String json) {
    return of(Contract.json(json));
  }

  static Settings settings(Map<String, String> properties) {
    return Settings.of(name -> Optional.ofNullable(
        properties.getOrDefault(name, name.equals(Settings.ENVIRONMENT) ? "test" : null)));
  }

  /** A table whose tenavu/errors.yaml holds {@code rows}, written as JSON. */
  static ErrorTable table(Path directory, JsonNode rows) {
    try {
      Path file = Files.createTempFile(directory, "errors", ".yaml");
      Files.writeString(file, "{\"tenavu_errors\": 1, \"rows\": " + rows + "}");
      URL url = file.toUri().toURL();
      return ErrorTable.load(name -> name.equals(ErrorTable.APPLICATION) ? url : null);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
