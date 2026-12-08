/*
 * Reads a Salesforce composite response answered with 200 (contract section 3, composite
 * responses). Why: no Mule error is raised for its failed sub-requests. Of a sub-request only the
 * status, the referenceId and a code-shaped errorCode are taken. What can go wrong: a value that
 * is not a composite response raises TENAVU-ERRORS:INVALID_COMPOSITE, with a message that repeats
 * nothing of it.
 */
package com.tenavu.errors;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.mule.runtime.api.streaming.bytes.CursorStreamProvider;
import org.mule.runtime.extension.api.exception.ModuleException;

import com.tenavu.errors.internal.mask.TextMasker;

/** The failed sub-requests of a response, decided by the error table. */
final class CompositeResponse {

  static final Pattern UPSTREAM_CODE = Pattern.compile("[A-Za-z0-9_]{1,80}");
  private static final int MAX_CAUSES = 20;

  private CompositeResponse() {
  }

  static CompositeResult read(Decision decision, Object response) {
    if (!(parsed(response) instanceof Map<?, ?> map) || !(map.get("compositeResponse") instanceof List<?> items)) {
      throw invalid();
    }
    List<Map<String, Object>> causes = new ArrayList<>();
    List<Integer> statuses = new ArrayList<>();
    for (Object entry : items) {
      if (!(entry instanceof Map<?, ?> item)) {
        throw invalid();
      }
      int status = status(item.get("httpStatusCode"));
      if (status >= 200 && status <= 299 || status == 304) {
        continue;
      }
      statuses.add(status);
      if (causes.size() < MAX_CAUSES) {
        causes.add(cause(decision, status, item));
      }
    }
    return new CompositeResult(statuses.isEmpty() ? "success" : "partial", causes,
        statuses.size() - causes.size(), statuses);
  }

  private static Map<String, Object> cause(Decision decision, int status, Map<?, ?> item) {
    Map<String, Object> cause = decision.received(status);
    if (item.get("referenceId") instanceof CharSequence id && id.length() > 0) {
      cause.put("referenceId", TextMasker.floor(id.toString()));
    }
    if (item.get("body") instanceof List<?> body && !body.isEmpty() && body.get(0) instanceof Map<?, ?> first
        && first.get("errorCode") instanceof CharSequence text) {
      String code = text.toString();
      // A code a detector would change is left out, never masked.
      if (UPSTREAM_CODE.matcher(code).matches() && code.equals(TextMasker.floor(code))) {
        cause.put("upstreamCode", code);
      }
    }
    return cause;
  }

  private static int status(Object value) {
    if (value instanceof Number number) {
      try {
        int status = new BigDecimal(number.toString()).intValueExact();
        if (status >= 100 && status <= 599) {
          return status;
        }
      } catch (ArithmeticException | NumberFormatException e) {
        throw invalid();
      }
    }
    throw invalid();
  }

  /** The value as it is, or read as JSON when it is text, bytes or a stream. */
  private static Object parsed(Object value) {
    try {
      if (value instanceof CharSequence text) {
        return Json.read(text.toString().getBytes(StandardCharsets.UTF_8));
      }
      if (value instanceof byte[] bytes) {
        return Json.read(bytes);
      }
      if (value instanceof CursorStreamProvider provider) {
        try (InputStream in = provider.openCursor()) {
          return Json.read(in.readAllBytes());
        }
      }
      if (value instanceof InputStream stream) {
        try (stream) {
          return Json.read(stream.readAllBytes());
        }
      }
      return value;
    } catch (IOException | RuntimeException e) {
      // Without the cause: a parser's message quotes what it read.
      throw invalid();
    }
  }

  private static ModuleException invalid() {
    return new ModuleException("The value is not a composite response: an object with a compositeResponse array "
        + "whose items have an httpStatusCode.", CompositeErrorType.INVALID_COMPOSITE);
  }
}
