/*
 * The memory of handled failures, and what one failure writes when it is handled again.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HandledFailuresTest {

  @Test
  @DisplayName("Memory full")
  void memoryFull() {
    HandledFailures handled = new HandledFailures();
    List<Object> causes = new ArrayList<>();
    for (int i = 0; i < 10_001; i++) {
      causes.add(new Object());
      assertTrue(handled.remember(causes.get(i)));
    }
    assertFalse(handled.remember(causes.get(10_000)), "the latest is still known");
    assertTrue(handled.remember(causes.get(0)), "the eldest was dropped: written again");
  }

  @Test
  @DisplayName("Private flow and caller, and a RETRY_EXHAUSTED over a written error: one event")
  void oneEvent() {
    RecordingLogger events = new RecordingLogger(false);
    ErrorHandling handling = new ErrorHandling(Failures.settings(Map.of()), ErrorTable.empty(), events,
        new RecordingLogger(false));
    Object cause = new Object();
    Object retry = new Object();
    ErrorHandling.Origin first = new ErrorHandling.Origin("APP:A", cause, null, ErrorEvent.Place.UNKNOWN);
    ErrorHandling.Origin wrapping =
        new ErrorHandling.Origin("MULE:RETRY_EXHAUSTED", retry, cause, ErrorEvent.Place.UNKNOWN);
    for (ErrorHandling.Origin origin : List.of(first, first, wrapping, wrapping)) {
      handling.handle(() -> Failures.of("{}"), () -> origin, "c-1", false, List::of);
    }
    assertEquals(1, events.messages.size());
  }
}
