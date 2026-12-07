/*
 * The items of vars.tenavuErrorList as the problem's errors. Why: the application may pass them
 * and nothing else of it is read; anything of another shape is left out and never fails the
 * handling. What can go wrong: a value that cannot be read gives no errors.
 */
package com.tenavu.errors;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads the variable. */
final class ApplicationErrors {

  private ApplicationErrors() {
  }

  /** {@code value} as the variable holds it; {@code json} when its media type is JSON. */
  static List<Map<String, Object>> of(Object value, boolean json) {
    try {
      Object items = value;
      if (json && value instanceof String text) {
        items = Json.read(text.getBytes(StandardCharsets.UTF_8));
      } else if (json && value instanceof byte[] bytes) {
        items = Json.read(bytes);
      } else if (json && value instanceof InputStream stream) {
        items = Json.read(stream.readNBytes(MuleFailures.MAX_BODY));
      }
      if (!(items instanceof List<?> list)) {
        return List.of();
      }
      List<Map<String, Object>> errors = new ArrayList<>();
      for (Object item : list) {
        if (item instanceof Map<?, ?> map) {
          Map<String, Object> error = new LinkedHashMap<>();
          Map<String, String> members = new LinkedHashMap<>();
          map.forEach((key, member) -> {
            if (member instanceof CharSequence text) {
              members.put(String.valueOf(key), text.toString());
            }
          });
          for (String name : List.of("detail", "pointer", "parameter", "header")) {
            if (members.containsKey(name)) {
              error.put(name, members.get(name));
            }
          }
          if (error.containsKey("detail")) {
            errors.add(error);
          }
        }
      }
      return errors;
    } catch (IOException | RuntimeException e) {
      return List.of();
    }
  }
}
