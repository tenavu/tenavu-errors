/*
 * What handle says besides the answer, and who writes the event (specs/error-handling).
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ErrorHandlingTest {

  private final RecordingLogger events = new RecordingLogger(false);
  private final ErrorHandling handling = new ErrorHandling(Failures.settings(Map.of()), ErrorTable.empty(), events,
      new RecordingLogger(false), true);

  private static ErrorHandling.Result handle(ErrorHandling handling, Supplier<ErrorHandling.Origin> origin,
      boolean http) {
    return handling.handle(() -> Failures.of("{}"), origin, "c-1", http, List::of);
  }

  private static ErrorHandling.Origin origin() {
    return new ErrorHandling.Origin("APP:A", new Object(), null, ErrorEvent.Place.UNKNOWN);
  }

  @Test
  @DisplayName("Result in a private flow and its caller; the connector writes no event")
  void privateFlowAndCaller() {
    ErrorHandling.Origin origin = origin();
    ErrorHandling.Result inner = handle(handling, () -> origin, true);
    ErrorHandling.Result outer = handle(handling, () -> origin, true);
    assertTrue(inner.answersHttp() && outer.answersHttp());
    assertTrue(inner.firstHandling());
    assertFalse(outer.firstHandling());
    assertTrue(events.messages.isEmpty());
  }

  @Test
  @DisplayName("No HTTP source")
  void noHttpSource() {
    assertFalse(handle(handling, ErrorHandlingTest::origin, false).answersHttp());
  }

  @Test
  @DisplayName("First handling unknown")
  void unknownOrigin() {
    assertTrue(handle(handling, () -> {
      throw new IllegalStateException("unreadable");
    }, true).firstHandling());
  }

  @Test
  @DisplayName("Handling breaks with the logger")
  void handlingBreaks() {
    ErrorHandling broken = new ErrorHandling(Failures.settings(Map.of()), failure -> {
      throw new IllegalStateException("boom");
    }, events, new RecordingLogger(false), true);
    ErrorHandling.Result result = handle(broken, ErrorHandlingTest::origin, true);
    assertEquals(500, result.status());
    assertTrue(result.body().contains("urn:tenavu:problem:internal"));
    assertTrue(result.firstHandling());
    assertTrue(events.messages.isEmpty());
  }

  @Test
  @DisplayName("Preparing the handling writes no event and does not count as a handling")
  void prepareLeavesNothing() {
    RecordingLogger warnings = new RecordingLogger(false);
    ErrorHandling own = new ErrorHandling(
        Failures.settings(Map.of("tenavu.errors.trusted_type_bases", "urn:acme:problem:")), ErrorTable.empty(),
        events, warnings);
    List<String> built = own.prepare();
    assertEquals(2, built.size());
    assertTrue(built.get(0).contains("urn:tenavu:problem:"), built.get(0));
    assertTrue(built.get(1).contains("HTTP:INTERNAL_SERVER_ERROR"), built.get(1));
    assertEquals(1, handling.prepare().size());
    assertTrue(events.messages.isEmpty());
    assertTrue(warnings.messages.isEmpty());
    assertTrue(handle(own, ErrorHandlingTest::origin, true).firstHandling());
    assertEquals(1, events.messages.size());
  }

  @Test
  @DisplayName("Preparing decides one failure and reads a called system's problem")
  void prepareRunsThePath() {
    Settings settings = Failures.settings(Map.of("tenavu.errors.trusted_type_bases", "urn:acme:problem:"));
    Decision decision = new Decision(settings, ErrorTable.empty());
    List<String> run = new ArrayList<>();
    RecordingLogger warnings = new RecordingLogger(false);
    new ErrorHandling(settings, failure -> {
      run.add("decided");
      return decision.decide(new Failure(failure.namespace(), failure.identifier(), failure.status(), null, () -> {
        run.add("read");
        return failure.lowerProblem().get();
      }, null, List.of(), List.of()));
    }, events, warnings).prepare();
    assertEquals(List.of("decided", "read"), run);
    assertTrue(warnings.messages.isEmpty());
  }

  @Test
  @DisplayName("A failure while preparing is a warning, not a failed deployment")
  void prepareNeverFails() {
    RecordingLogger warnings = new RecordingLogger(false);
    new ErrorHandling(Failures.settings(Map.of()), failure -> {
      throw new IllegalStateException("boom");
    }, events, warnings).prepare();
    assertEquals(1, warnings.messages.size());
    assertFalse(warnings.messages.get(0).contains("boom"));
    assertTrue(events.messages.isEmpty());
  }

  @Test
  @DisplayName("The warning when the file and the logger do not match")
  void warnings() {
    List<String> with = List.of("HTTP", "Tenavu Logger");
    List<String> without = List.of("HTTP");
    assertTrue(TenavuErrorsConfig.loggerWarning(false, with).contains("tenavu/errors-with-logger.xml"));
    assertTrue(TenavuErrorsConfig.loggerWarning(true, without).contains("no error event"));
    assertNull(TenavuErrorsConfig.loggerWarning(true, with));
    assertNull(TenavuErrorsConfig.loggerWarning(false, without));
  }
}
