/*
 * The pinned copies of the contract's schemas and vectors, as the tests read them.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class Contract {

  static final ObjectMapper JSON = new ObjectMapper();
  private static final Path ROOT = Path.of("src/test/resources/contract");
  private static final Schema PROBLEM = schema("problem");
  private static final Schema EVENT = schema("log-event");

  private Contract() {
  }

  private static Schema schema(String name) {
    return SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        .getSchema(read(ROOT.resolve("schemas/" + name + ".schema.json")));
  }

  private static String read(Path path) {
    try {
      return Files.readString(path);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static JsonNode json(String text) {
    try {
      return JSON.readTree(text);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static List<JsonNode> cases(String file) {
    List<JsonNode> cases = new ArrayList<>();
    json(read(ROOT.resolve("vectors/" + file))).get("cases").forEach(cases::add);
    return cases;
  }

  static JsonNode validProblem(String body) {
    assertEquals(List.of(), PROBLEM.validate(body, InputFormat.JSON), body);
    return json(body);
  }

  static JsonNode validEvent(String line) {
    assertEquals(1, line.lines().count(), "an event is one line");
    assertEquals(List.of(), EVENT.validate(line, InputFormat.JSON), line);
    return json(line);
  }
}
