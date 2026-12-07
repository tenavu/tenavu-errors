/*
 * The rules for values outside content and payload (contract section 2), over the top-level
 * attributes of an event. Why: the event of this connector goes through the same rules as the
 * logger's, and the contract's attribute vectors run against this class.
 */
package com.tenavu.errors.internal.mask;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Masks a flat map of attributes. */
public final class AttributeMasking {

  private static final Set<String> ENVELOPE = Set.of("timestamp", "severity_text", "severity_number", "trace_id",
      "span_id", "service.name", "service.version", "deployment.environment.name", "tenavu.contract.version",
      "tenavu.correlation_id", "tenavu.masked_fields", "tenavu.truncated");
  private static final String USER_ID = "user.id";

  private AttributeMasking() {
  }

  /** The attributes to write, and the keys that were masked or removed. */
  public record Masked(Map<String, Object> attributes, List<String> paths) {
  }

  public static Masked mask(Map<String, ?> attributes) {
    Map<String, Object> out = new LinkedHashMap<>();
    List<String> paths = new ArrayList<>();
    attributes.forEach((key, value) -> {
      if (ENVELOPE.contains(key)) {
        out.put(key, value);
      } else if (!TextMasker.floor(key).equals(key)) {
        // Removed and not recorded: the key itself holds the secret.
        return;
      } else if (floorName(key)) {
        paths.add(key);
      } else if (USER_ID.equals(key)) {
        out.put(key, TextMasker.REDACTED);
        paths.add(key);
      } else {
        Object masked = value(value);
        out.put(key, masked);
        if (!masked.equals(value)) {
          paths.add(key);
        }
      }
    });
    return new Masked(out, paths);
  }

  /** Any run of the last dot-separated segments of the key is a floor name. */
  private static boolean floorName(String key) {
    for (int from = 0; from >= 0; from = key.indexOf('.', from) + 1) {
      if (Names.isFloor(key.substring(from))) {
        return true;
      }
      if (key.indexOf('.', from) < 0) {
        break;
      }
    }
    return false;
  }

  private static Object value(Object value) {
    if (value instanceof List<?> list) {
      List<Object> out = new ArrayList<>(list.size());
      for (Object element : list) {
        Object masked = value(element);
        if (element instanceof Number && !masked.equals(element)) {
          return TextMasker.REDACTED;
        }
        out.add(masked);
      }
      return out;
    }
    if (value instanceof String text) {
      return TextMasker.detect(text);
    }
    if (value instanceof Number number) {
      String plain = new BigDecimal(number.toString()).toPlainString();
      String masked = TextMasker.detect(plain);
      return masked.equals(plain) ? value : masked;
    }
    return value;
  }
}
