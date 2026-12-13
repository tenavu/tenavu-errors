/*
 * One handling of one failure: the answer for the caller, and the event, once per failure. Why:
 * this is where "handling never fails" holds: whatever goes wrong, the answer is 500 internal
 * and the warning names only the class of what went wrong, never a value or a message of it.
 */
package com.tenavu.errors;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import org.slf4j.Logger;

/** Shared by every execution of an application. */
final class ErrorHandling {

  static final String PROBLEM_JSON = "application/problem+json";

  /** What the handler leaves for the listener. */
  record Result(int status, String body, Map<String, String> headers, boolean answersHttp,
      boolean firstHandling) {
  }

  /**
   * What identifies a failure and says where it happened. {@code retried} is the cause of the
   * error a RETRY_EXHAUSTED gave up on, otherwise null.
   */
  record Origin(String errorType, Object cause, Object retried, ErrorEvent.Place place) {
    static final Origin UNKNOWN = new Origin(null, null, null, ErrorEvent.Place.UNKNOWN);
  }

  private final Settings settings;
  private final Decision decision;
  private final Function<Failure, Decision.Answer> decide;
  private final Logger events;
  private final Logger warnings;
  private final boolean loggerWritesEvent;
  private final HandledFailures handled = new HandledFailures();

  ErrorHandling(Settings settings, ErrorTable table, Logger events, Logger warnings) {
    this(settings, table, events, warnings, false);
  }

  ErrorHandling(Settings settings, ErrorTable table, Logger events, Logger warnings, boolean loggerWritesEvent) {
    this.loggerWritesEvent = loggerWritesEvent;
    this.settings = settings;
    this.decision = new Decision(settings, table);
    this.decide = decision::decide;
    this.events = events;
    this.warnings = warnings;
  }

  /** With a decision of the test's own, to inject a fault. */
  ErrorHandling(Settings settings, Function<Failure, Decision.Answer> decide, Logger events, Logger warnings) {
    this(settings, decide, events, warnings, false);
  }

  ErrorHandling(Settings settings, Function<Failure, Decision.Answer> decide, Logger events, Logger warnings,
      boolean loggerWritesEvent) {
    this.loggerWritesEvent = loggerWritesEvent;
    this.settings = settings;
    this.decision = new Decision(settings, ErrorTable.empty());
    this.decide = decide;
    this.events = events;
    this.warnings = warnings;
  }

  /** The tables in effect, for reading a composite response. */
  Decision decision() {
    return decision;
  }

  /**
   * Runs one made-up failure through the decision, the problem and the event, and neither keeps nor
   * writes it. Why: most classes of this path, the JSON library's above all, are then loaded at the
   * deployment and not while the first failure waits for its answer. Reading the Mule error is not
   * in it. What goes wrong here is only warned about.
   *
   * @return what was built: the problem and, unless the logger writes the event, the event's line;
   *         empty when it failed
   */
  List<String> prepare() {
    try {
      Failure madeUp = new Failure("HTTP", "INTERNAL_SERVER_ERROR", 500, null, ErrorHandling::lowerProblem, null,
          List.of(), List.of());
      Decision.Answer answer = decide.apply(madeUp);
      String problem = body(answer, "unknown", List.of());
      if (loggerWritesEvent) {
        return List.of(problem);
      }
      return List.of(problem, ErrorEvent.line(settings, new ErrorEvent.Fields("unknown", madeUp.type(),
          ErrorEvent.Place.UNKNOWN, null, null, answer.status(), true), Instant.now()));
    } catch (RuntimeException | StackOverflowError | LinkageError e) {
      warn("errors are still handled, the first one may take longer: preparing for it failed", e);
      return List.of();
    }
  }

  /** A called system's problem for {@link #prepare()}, read as a real one is. */
  private static Map<String, Object> lowerProblem() {
    try {
      Json.read("{\"type\": \"about:blank\", \"status\": 500}".getBytes(StandardCharsets.UTF_8));
      return null;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  Result handle(Supplier<Failure> failure, Supplier<Origin> origin, String correlationId, boolean http,
      Supplier<List<Map<String, Object>>> applicationErrors) {
    String correlation = correlationId == null || correlationId.isEmpty() ? "unknown" : correlationId;
    Decision.Answer answer;
    String body;
    try {
      answer = decide.apply(failure.get());
      body = body(answer, correlation, applicationErrors.get());
    } catch (RuntimeException | StackOverflowError | LinkageError e) {
      warn("the response could not be decided, 500 is answered", e);
      answer = decision.internal();
      body = body(answer, correlation, List.of());
    }
    boolean first = event(origin, answer, correlation, http);
    Map<String, String> headers = answer.retryAfter() == null ? Map.of() : Map.of("Retry-After", answer.retryAfter());
    return new Result(answer.status(), body, headers, http, first);
  }

  /** The members in the contract's order, correlationId after detail; passed-up errors win. */
  private static String body(Decision.Answer answer, String correlationId,
      List<Map<String, Object>> applicationErrors) {
    Map<String, Object> decided = answer.problem();
    Map<String, Object> problem = new LinkedHashMap<>();
    for (String member : List.of("type", "title", "status", "detail")) {
      if (decided.containsKey(member)) {
        problem.put(member, decided.get(member));
      }
    }
    problem.put("correlationId", correlationId);
    if (!applicationErrors.isEmpty()) {
      problem.put("errors", applicationErrors);
    }
    decided.forEach((member, value) -> {
      if ("errors".equals(member) || !problem.containsKey(member)) {
        problem.put(member, value);
      }
    });
    return Json.write(problem);
  }

  /**
   * Writes the event, unless the logger writes it, and says whether this handling is the one that
   * writes it. When that cannot be known it is: a second event is better than none.
   */
  private boolean event(Supplier<Origin> origin, Decision.Answer answer, String correlationId, boolean http) {
    boolean first = true;
    try {
      Origin from;
      try {
        from = origin.get();
      } catch (RuntimeException | StackOverflowError | LinkageError e) {
        warn("the failing processor could not be read", e);
        from = Origin.UNKNOWN;
      }
      // Remembered also when the retried error was written: the caller's handling writes none.
      boolean written = handled.knows(from.retried());
      first = handled.remember(from.cause()) && !written;
      if (!first || loggerWritesEvent) {
        return first;
      }
      Object code = answer.problem().get("code");
      String line = ErrorEvent.line(settings, new ErrorEvent.Fields(correlationId, from.errorType(), from.place(),
          (String) answer.problem().get("type"), (String) code, answer.status(), http), Instant.now());
      ErrorEvent.write(events, answer.status(), line);
    } catch (RuntimeException | StackOverflowError | LinkageError e) {
      warn("the error event could not be written", e);
    }
    return first;
  }

  private void warn(String what, Throwable failure) {
    warnings.warn("tenavu-errors: {} ({})", what, failure.getClass().getName());
  }
}
