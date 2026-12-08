/*
 * The status, headers and problem of one failure (contract section 3): retries, composite
 * errors, problems passed up from a trusted base, Retry-After and the application's own
 * raise-error message. Why: one class holds the response rules, and the contract's error
 * vectors run against it. What can go wrong: it may throw on a failure it cannot read; the
 * caller (ErrorHandling) answers 500 then.
 */
package com.tenavu.errors;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.tenavu.errors.internal.mask.TextMasker;

/** Decides the answer of a failure. Immutable and shared by every execution. */
final class Decision {

  private static final int MAX_CAUSES = 20;
  private static final String TYPE = "type";
  private static final String TITLE = "title";
  private static final String STATUS = "status";
  private static final String DETAIL = "detail";
  private static final String CODE = "code";
  private static final String ORIGIN = "origin";
  private static final String ERRORS = "errors";
  private static final String CAUSES = "causes";
  private static final String CAUSES_OMITTED = "causes_omitted";
  private static final List<String> LOCATORS = List.of("pointer", "parameter", "header");

  /**
   * {@code problem} has every member but correlationId; {@code retryAfter} is null when the
   * header is not sent; {@code row} is the row that decided.
   */
  record Answer(int status, Map<String, Object> problem, String retryAfter, Row row) {
  }

  private final Settings settings;
  private final ErrorTable table;

  Decision(Settings settings, ErrorTable table) {
    this.settings = settings;
    this.table = table;
  }

  Answer decide(Failure failure) {
    if (failure.isRetry()) {
      Failure retried = failure.suppressed().get(0);
      // A row for the RETRY_EXHAUSTED type wins; the message, headers and body stay the retried one's.
      Row row = table.typeRow(failure.namespace(), failure.identifier());
      return row == null ? decide(retried) : single(retried, row);
    }
    if (failure.isComposite()) {
      return composite(failure);
    }
    return single(failure, row(failure));
  }

  /** The row that decides a failure. It reads no body: nothing a called system sent changes it. */
  private Row row(Failure failure) {
    if (failure.isRetry()) {
      Row named = table.typeRow(failure.namespace(), failure.identifier());
      return named != null ? named : row(failure.suppressed().get(0));
    }
    if (failure.isComposite()) {
      Row named = table.typeRow(failure.namespace(), failure.identifier());
      return named != null ? named : fromChildren(failure);
    }
    return table.row(failure.namespace(), failure.identifier(), failure.status());
  }

  /** A cause for a called system's status alone: no error type, trusted problem or Retry-After. */
  Map<String, Object> received(int status) {
    Failure failure = new Failure("", "", status, null, () -> null, null, List.of(), List.of());
    return cause(single(failure, row(failure)).problem());
  }

  private static Map<String, Object> cause(Map<String, Object> decided) {
    Map<String, Object> cause = new LinkedHashMap<>();
    for (String member : List.of(TYPE, TITLE, STATUS, DETAIL, CODE, ORIGIN)) {
      if (decided.get(member) != null) {
        cause.put(member, decided.get(member));
      }
    }
    return cause;
  }

  /** The answer when the decision itself fails: 500 internal, whatever the tables say. */
  Answer internal() {
    Row row = Row.of(500);
    return new Answer(row.status(), problem(row), null, row);
  }

  private Map<String, Object> problem(Row row) {
    Map<String, Object> problem = new LinkedHashMap<>();
    problem.put(TYPE, settings.typeBase() + row.slug());
    problem.put(TITLE, row.title());
    problem.put(STATUS, row.status());
    problem.put(DETAIL, row.detail());
    if (row.code() != null) {
      problem.put(CODE, row.code());
    }
    problem.put(ORIGIN, settings.serviceName());
    return problem;
  }

  private Answer single(Failure failure, Row row) {
    Map<String, Object> problem = problem(row);
    if (failure.raiseMessage() != null && !failure.raiseMessage().isEmpty()) {
      problem.put(DETAIL, TextMasker.floor(failure.raiseMessage()));
    }
    passUp(failure, row, problem);
    Integer received = failure.status();
    boolean retryAfter = received != null && (received == 429 || received == 503)
        && (row.status() == 429 || row.status() == 503);
    return new Answer(row.status(), problem,
        retryAfter && RetryAfter.isValid(failure.retryAfter()) ? failure.retryAfter() : null, row);
  }

  /** Members of a trusted problem; each only when present and valid. */
  private void passUp(Failure failure, Row row, Map<String, Object> problem) {
    Integer received = failure.status();
    if (settings.trustedBases().isEmpty() || received == null
        || received == 401 || received == 403 || received == 407) {
      return;
    }
    Map<String, Object> lower = failure.lowerProblem().get();
    if (lower == null || !(lower.get(TYPE) instanceof String type) || !Settings.ABSOLUTE.matcher(type).matches()
        || settings.trustedBases().stream().noneMatch(type::startsWith)) {
      return;
    }
    if (received == row.status()) {
      problem.put(TYPE, type);
      if (text(lower.get(TITLE))) {
        problem.put(TITLE, lower.get(TITLE));
      }
      // A detail not taken is left out: the row's would describe another problem.
      problem.remove(DETAIL);
      if (lower.get(DETAIL) instanceof String detail) {
        problem.put(DETAIL, detail);
      }
      if (validErrors(lower.get(ERRORS))) {
        problem.put(ERRORS, lower.get(ERRORS));
      }
      if (validCauses(lower.get(CAUSES))) {
        problem.put(CAUSES, lower.get(CAUSES));
        Long omitted = integer(lower.get(CAUSES_OMITTED));
        if (omitted != null && omitted >= 1) {
          problem.put(CAUSES_OMITTED, omitted);
        }
      }
    }
    if (text(lower.get(CODE))) {
      problem.put(CODE, lower.get(CODE));
    }
    if (text(lower.get(ORIGIN))) {
      problem.put(ORIGIN, lower.get(ORIGIN));
    }
  }

  private Answer composite(Failure failure) {
    List<Map<String, Object>> causes = new ArrayList<>();
    int omitted = causes(failure, causes);
    Row row = row(failure);
    Map<String, Object> problem = problem(row);
    if (!causes.isEmpty()) {
      problem.put(CAUSES, causes);
    }
    if (omitted > 0) {
      problem.put(CAUSES_OMITTED, omitted);
    }
    return new Answer(row.status(), problem, null, row);
  }

  /** All children the same status: that status, with their row or the default table's. */
  private Row fromChildren(Failure failure) {
    Row common = null;
    boolean oneRow = true;
    for (Failure.Route route : failure.children()) {
      Row row = row(route.failure());
      if (common == null) {
        common = row;
      } else if (row.status() != common.status()) {
        return table.any();
      } else if (!row.equals(common)) {
        oneRow = false;
      }
    }
    if (common == null) {
      return table.any();
    }
    return oneRow ? common : Row.of(common.status());
  }

  /** Adds the causes depth first and returns how many did not fit. */
  private int causes(Failure composite, List<Map<String, Object>> causes) {
    int omitted = 0;
    for (Failure.Route route : composite.children()) {
      Failure child = route.failure();
      Failure unwrapped = child;
      while (unwrapped.isRetry()) {
        unwrapped = unwrapped.suppressed().get(0);
      }
      if (unwrapped.isComposite()) {
        omitted += causes(unwrapped, causes);
      } else if (causes.size() >= MAX_CAUSES) {
        omitted++;
      } else {
        Map<String, Object> cause = cause(decide(child).problem());
        cause.put("route", route.index());
        causes.add(cause);
      }
    }
    return omitted;
  }

  private static boolean text(Object value) {
    return value instanceof String text && !text.isEmpty();
  }

  /** A JSON number with no fraction, or null. */
  private static Long integer(Object value) {
    if (!(value instanceof Number number)) {
      return null;
    }
    try {
      return new BigDecimal(number.toString()).longValueExact();
    } catch (ArithmeticException | NumberFormatException e) {
      return null;
    }
  }

  /** The definition of errors in problem.schema.json. */
  private static boolean validErrors(Object value) {
    if (!(value instanceof List<?> list)) {
      return false;
    }
    for (Object item : list) {
      if (!(item instanceof Map<?, ?> map) || !(map.get(DETAIL) instanceof String)) {
        return false;
      }
      for (Map.Entry<?, ?> entry : map.entrySet()) {
        if (!(DETAIL.equals(entry.getKey()) || LOCATORS.contains(String.valueOf(entry.getKey())))
            || !(entry.getValue() instanceof String)) {
          return false;
        }
      }
    }
    return true;
  }

  /** The definition of causes in problem.schema.json; format is not asserted. */
  private static boolean validCauses(Object value) {
    if (!(value instanceof List<?> list) || list.size() > MAX_CAUSES) {
      return false;
    }
    for (Object item : list) {
      if (!(item instanceof Map<?, ?> cause) || !(cause.get(TYPE) instanceof String)
          || !(cause.get(TITLE) instanceof String)) {
        return false;
      }
      Long status = integer(cause.get(STATUS));
      if (status == null || status < 400 || status > 599 || status == 408) {
        return false;
      }
      for (Map.Entry<?, ?> entry : cause.entrySet()) {
        Object member = entry.getValue();
        boolean valid = switch (String.valueOf(entry.getKey())) {
          case TYPE, TITLE, STATUS -> true;
          case DETAIL -> member instanceof String;
          case CODE, ORIGIN, "referenceId" -> text(member);
          case "upstreamCode" -> member instanceof String code && CompositeResponse.UPSTREAM_CODE.matcher(code).matches();
          case "route" -> integer(member) != null && integer(member) >= 0;
          default -> false;
        };
        if (!valid) {
          return false;
        }
      }
    }
    return true;
  }
}
