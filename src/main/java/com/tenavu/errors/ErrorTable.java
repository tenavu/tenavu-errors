/*
 * The application's table (tenavu/errors.yaml), the company catalogs it extends
 * (tenavu/errors/<name>.yaml, from a jar) and the lookup order over them and the default table
 * (contract section 3). How to use: load once at deployment, then row() for each failure. What
 * can go wrong: a missing or invalid file, a cycle or conflicting slugs throw
 * IllegalStateException naming the file, which stops the deployment.
 */
package com.tenavu.errors;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;

/** The effective rows of an application. */
final class ErrorTable {

  static final String APPLICATION = "tenavu/errors.yaml";
  private static final String ANY = "ANY";

  private static final Pattern NAME = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");
  private static final Pattern KEY = Pattern.compile("^(([A-Z][A-Z0-9_-]*|\\*):[A-Z][A-Z0-9_]*|[45][0-9]{2}|ANY)$");
  private static final Set<String> FILE_KEYS = Set.of("tenavu_errors", "extends", "rows");
  private static final Set<String> ROW_KEYS = Set.of("status", "slug", "title", "detail", "code");

  /** The default table for errors with no response status, by type. */
  private static final Map<String, Row> DEFAULT_TYPES = Map.ofEntries(
      Map.entry("APIKIT:BAD_REQUEST", Row.of(400)), Map.entry("MULE:VALIDATION", Row.of(400)),
      Map.entry("MULE:SERVER_SECURITY", Row.of(401)), Map.entry("MULE:NOT_PERMITTED", Row.of(403)),
      Map.entry("APIKIT:NOT_FOUND", Row.of(404)), Map.entry("APIKIT:METHOD_NOT_ALLOWED", Row.of(405)),
      Map.entry("APIKIT:NOT_ACCEPTABLE", Row.of(406)), Map.entry("APIKIT:UNSUPPORTED_MEDIA_TYPE", Row.of(415)),
      Map.entry("APIKIT:NOT_IMPLEMENTED", Row.of(501)), Map.entry("MULE:EXPRESSION", Row.of(500)),
      Map.entry("MULE:TRANSFORMATION", Row.of(500)), Map.entry("*:TIMEOUT", Row.of(504)),
      Map.entry("*:CONNECTIVITY", Row.of(503)), Map.entry("*:RETRY_EXHAUSTED", Row.of(503)));

  private final Map<String, Row> rows;

  private ErrorTable(Map<String, Row> rows) {
    this.rows = rows;
  }

  static ErrorTable empty() {
    return new ErrorTable(Map.of());
  }

  /** The lookup order, steps 1 to 5; {@code status} is the response's, or null. */
  Row row(String namespace, String identifier, Integer status) {
    Row row = typeRow(namespace, identifier);
    if (row == null && status != null) {
      row = rows.get(String.valueOf(status));
    }
    if (row == null) {
      row = status != null ? byStatus(status) : byType(DEFAULT_TYPES, namespace, identifier);
    }
    return row != null ? row : any();
  }

  /** Step 1: the application's row for the exact type, then for *:IDENTIFIER. */
  Row typeRow(String namespace, String identifier) {
    return byType(rows, namespace, identifier);
  }

  /** Steps 4 and 5. */
  Row any() {
    Row row = rows.get(ANY);
    return row != null ? row : Row.of(500);
  }

  private static Row byType(Map<String, Row> table, String namespace, String identifier) {
    Row row = table.get(namespace + ":" + identifier);
    return row != null ? row : table.get("*:" + identifier);
  }

  /** The default table for a called system's status; null when no row matches. */
  private static Row byStatus(int status) {
    if (status == 401 || status == 403 || status == 407) {
      return Row.refusedBelow();
    }
    if (status == 408) {
      return Row.of(504);
    }
    if (status == 429) {
      return Row.of(503);
    }
    if (status >= 400 && status < 500) {
      return Row.of(status);
    }
    if (status >= 500 && status <= 502) {
      return Row.of(502);
    }
    return status == 503 || status == 504 ? Row.of(status) : null;
  }

  /** A row as written, with the file that holds it. */
  private record Written(String file, int status, String slug, String title, String detail, String code) {
  }

  /** {@code resource} finds a classpath resource of the application, or returns null. */
  static ErrorTable load(Function<String, URL> resource) {
    URL application = resource.apply(APPLICATION);
    if (application == null) {
      return empty();
    }
    Map<String, Written> rows = new LinkedHashMap<>();
    read(APPLICATION, application, resource, new LinkedHashSet<>(), new LinkedHashSet<>(), rows);
    return new ErrorTable(resolve(rows));
  }

  /** Depth first: each catalog after the ones it extends and only once; the file's rows last. */
  private static void read(String file, URL url, Function<String, URL> resource, Set<String> walking,
      Set<String> done, Map<String, Written> rows) {
    Map<?, ?> document = document(file, url);
    walking.add(file);
    for (String name : extended(file, document)) {
      String catalog = "tenavu/errors/" + name + ".yaml";
      if (walking.contains(catalog)) {
        throw invalid(catalog, "the catalogs extend each other in a cycle");
      }
      if (done.contains(catalog)) {
        continue;
      }
      URL found = resource.apply(catalog);
      if (found == null) {
        throw invalid(catalog, "named by " + file + " and not on the classpath");
      }
      read(catalog, found, resource, walking, done, rows);
    }
    walking.remove(file);
    done.add(file);
    rows(file, document, rows);
  }

  private static Map<?, ?> document(String file, URL url) {
    try (InputStream in = url.openStream()) {
      Object document = new Load(LoadSettings.builder().build()).loadFromInputStream(in);
      if (!(document instanceof Map<?, ?> map) || !Integer.valueOf(1).equals(map.get("tenavu_errors"))) {
        throw invalid(file, "it must be a map with tenavu_errors: 1");
      }
      if (!FILE_KEYS.containsAll(map.keySet())) {
        throw invalid(file, "only tenavu_errors, extends and rows are allowed");
      }
      return map;
    } catch (IOException | YamlEngineException e) {
      throw invalid(file, "it cannot be read as YAML (" + e.getClass().getSimpleName() + ")");
    }
  }

  private static List<String> extended(String file, Map<?, ?> document) {
    if (!document.containsKey("extends")) {
      return List.of();
    }
    List<String> names = new ArrayList<>();
    if (document.get("extends") instanceof List<?> list) {
      for (Object entry : list) {
        if (entry instanceof String name && NAME.matcher(name).matches() && !names.contains(name)) {
          names.add(name);
        }
      }
      if (names.size() == list.size()) {
        return names;
      }
    }
    throw invalid(file, "extends must be a list of different catalog names");
  }

  private static void rows(String file, Map<?, ?> document, Map<String, Written> rows) {
    if (!document.containsKey("rows")) {
      return;
    }
    if (!(document.get("rows") instanceof Map<?, ?> written)) {
      throw invalid(file, "rows must be a map");
    }
    Set<String> keys = new LinkedHashSet<>();
    written.forEach((rawKey, rawRow) -> {
      String key = String.valueOf(rawKey);
      if (!KEY.matcher(key).matches() || !keys.add(key)) {
        throw invalid(file, "a row key is not an error type, a status or ANY, or is repeated");
      }
      if (!(rawRow instanceof Map<?, ?> row) || !ROW_KEYS.containsAll(row.keySet())) {
        throw invalid(file, "row " + key + " may hold only status, slug, title, detail and code");
      }
      if (!(row.get("status") instanceof Integer status) || status < 400 || status > 599 || status == 408) {
        throw invalid(file, "row " + key + ": status must be from 400 to 599 and not 408");
      }
      if (!(row.get("slug") instanceof String slug) || !NAME.matcher(slug).matches()) {
        throw invalid(file, "row " + key + ": slug must be lowercase words joined by -");
      }
      rows.put(key, new Written(file, status, slug, text(file, key, row, "title"),
          text(file, key, row, "detail"), text(file, key, row, "code")));
    });
  }

  private static String text(String file, String key, Map<?, ?> row, String member) {
    if (!row.containsKey(member)) {
      return null;
    }
    if (row.get(member) instanceof String text && !text.isEmpty()) {
      return text;
    }
    throw invalid(file, "row " + key + ": " + member + " must be a text that is not empty");
  }

  /** Titles and details filled in; the slug rules of "Titles" checked over the rows in effect. */
  private static Map<String, Row> resolve(Map<String, Written> written) {
    Map<String, Row> out = new HashMap<>();
    Map<String, Row> bySlug = new HashMap<>();
    written.forEach((key, row) -> {
      Integer fixed = Statuses.statusOfDefault(row.slug());
      String title;
      if (fixed == null) {
        title = row.title() != null ? row.title() : Statuses.ownTitle(row.status());
      } else {
        boolean status = fixed == 0 ? Statuses.isClientErrorStatus(row.status()) : fixed == row.status();
        title = Statuses.title(row.status());
        if (!status || row.title() != null && !row.title().equals(title)) {
          throw invalid(row.file(), "row " + key + ": the slug " + row.slug()
              + " has a fixed status and title; use a slug of your own to change them");
        }
      }
      Row resolved = new Row(row.status(), row.slug(), title,
          row.detail() != null ? row.detail() : Statuses.detail(row.slug()), row.code());
      Row same = bySlug.put(row.slug(), resolved);
      // client-error serves several statuses.
      if (same != null && (!same.title().equals(title)
          || same.status() != row.status() && !Statuses.CLIENT_ERROR.equals(row.slug()))) {
        throw invalid(row.file(), "row " + key + ": two rows give the slug " + row.slug()
            + " a different status or title");
      }
      out.put(key, resolved);
    });
    return Map.copyOf(out);
  }

  private static IllegalStateException invalid(String file, String reason) {
    return new IllegalStateException(file + ": " + reason);
  }
}
