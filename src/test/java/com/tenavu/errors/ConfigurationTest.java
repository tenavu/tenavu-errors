/*
 * The properties and tables that stop a deployment, and the order of catalogs. tenavu/tenavu-tests
 * shows the same with whole applications.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationTest {

  @TempDir
  Path directory;

  private ErrorTable load(Map<String, String> files) {
    return ErrorTable.load(name -> {
      String content = files.get(name);
      if (content == null) {
        return null;
      }
      try {
        Path file = Files.createTempFile(directory, "table", ".yaml");
        Files.writeString(file, content);
        return file.toUri().toURL();
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    });
  }

  private static String file(String body) {
    return "tenavu_errors: 1\n" + body;
  }

  @Test
  @DisplayName("Properties checked at deployment")
  void properties() {
    for (Map.Entry<String, String> wrong : List.of(Map.entry(Settings.ENVIRONMENT, ""),
        Map.entry(Settings.LAYER, "System"), Map.entry(Settings.TYPE_BASE, "problems/"),
        Map.entry(Settings.TRUSTED, "https://a.example/, https://api.acme.com"))) {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
          () -> Failures.settings(Map.of(wrong.getKey(), wrong.getValue())));
      assertTrue(e.getMessage().startsWith(wrong.getKey()), e.getMessage());
    }
    assertEquals(List.of("https://a.example/", "urn:acme:"),
        Failures.settings(Map.of(Settings.TRUSTED, " https://a.example/ ,, urn:acme:")).trustedBases());
  }

  @Test
  @DisplayName("Tables checked at deployment, naming the file")
  void tables() {
    for (String wrong : List.of(
        file("rows: {\"APP:A\": {status: 408, slug: slow}}"),
        file("rows: {\"APP:A\": {status: 404, slug: internal}}"),
        file("rows: {\"APP:A\": {status: 404, slug: not-found, title: Missing}}"),
        file("rows: {\"APP:A\": {status: 404, slug: gone-away}, \"APP:B\": {status: 409, slug: gone-away}}"),
        file("rows: {\"app:a\": {status: 404, slug: x}}"),
        file("rows: {\"APP:A\": {status: 404, slug: x, extra: 1}}"),
        file("extends: [missing]"),
        "tenavu_errors: 2", "rows: [", "[]")) {
      IllegalStateException e = assertThrows(IllegalStateException.class,
          () -> load(Map.of("tenavu/errors.yaml", wrong)), wrong);
      assertTrue(e.getMessage().startsWith("tenavu/errors"), e.getMessage());
    }
    IllegalStateException cycle = assertThrows(IllegalStateException.class, () -> load(Map.of(
        "tenavu/errors.yaml", file("extends: [a]"), "tenavu/errors/a.yaml", file("extends: [b]"),
        "tenavu/errors/b.yaml", file("extends: [a]"))));
    assertTrue(cycle.getMessage().contains("cycle"), cycle.getMessage());
  }

  @Test
  @DisplayName("No table: the default table answers")
  void noTable() {
    assertEquals(503, load(Map.of()).row("HTTP", "CONNECTIVITY", null).status());
  }

  @Test
  @DisplayName("Catalogs apply in order, each once, and the application's rows last")
  void catalogs() {
    ErrorTable table = load(Map.of(
        "tenavu/errors.yaml", file("extends: [a, b]\nrows: {\"APP:C\": {status: 409, slug: mine}}"),
        "tenavu/errors/base.yaml", file("rows: {\"APP:A\": {status: 400, slug: from-base}, 429: {status: 429, slug: slow-down}}"),
        "tenavu/errors/a.yaml", file("extends: [base]\nrows: {\"APP:A\": {status: 404, slug: from-a}, \"APP:C\": {status: 400, slug: from-a-c}}"),
        "tenavu/errors/b.yaml", file("extends: [base]\nrows: {\"APP:B\": {status: 422, slug: from-b}}")));
    assertEquals("from-a", table.row("APP", "A", null).slug());
    assertEquals("from-b", table.row("APP", "B", null).slug());
    assertEquals("mine", table.row("APP", "C", null).slug());
    assertEquals("slow-down", table.row("HTTP", "X", 429).slug());
    assertEquals("Client error", table.row("HTTP", "X", 429).title());
  }

  @Test
  @DisplayName("Errors of another shape, Mixed items")
  void applicationErrors() {
    assertEquals(List.of(), ApplicationErrors.of("a string", false));
    assertEquals(List.of(), ApplicationErrors.of(List.of(), false));
    assertEquals(List.of(Map.of("detail", "a"), Map.of("detail", "b")), ApplicationErrors.of(
        List.of(Map.of("detail", "a"), Map.of("detail", "b", "pointer", 5), Map.of("pointer", "/x")), false));
    assertEquals(List.of(Map.of("detail", "a")), ApplicationErrors.of("[{\"detail\":\"a\",\"other\":\"z\"}]", true));
    assertEquals(List.of(), ApplicationErrors.of("[{", true));
  }
}
