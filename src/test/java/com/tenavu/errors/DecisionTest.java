/*
 * What the decision reads and passes on: bodies of a composite's children, and Retry-After.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DecisionTest {

  private final Decision decision = new Decision(
      Failures.settings(Map.of(Settings.TRUSTED, "https://api.acme.com/problems/")), ErrorTable.empty());

  @Test
  @DisplayName("Too many: a body is read once for each cause and for no other child")
  void readsOnlyTheBodiesOfTheCauses() {
    List<AtomicInteger> reads = new ArrayList<>();
    List<Failure.Route> children = new ArrayList<>();
    for (int i = 0; i < 25; i++) {
      AtomicInteger count = new AtomicInteger();
      reads.add(count);
      children.add(new Failure.Route(i, new Failure("HTTP", "NOT_FOUND", 404, null, () -> {
        count.incrementAndGet();
        return null;
      }, null, List.of(), List.of())));
    }
    Decision.Answer answer = decision.decide(new Failure("MULE", "COMPOSITE_ROUTING", null, null, () -> null,
        null, List.of(), children));

    assertEquals(404, answer.status());
    for (int i = 0; i < 25; i++) {
      assertEquals(i < 20 ? 1 : 0, reads.get(i).get(), "child " + i);
    }
  }

  @Test
  @DisplayName("Too many: a doubly retried composite gives its children as causes")
  void unwrapsNestedRetriesInCauses() {
    List<AtomicInteger> reads = new ArrayList<>();
    List<Failure.Route> inner = new ArrayList<>();
    for (int i = 0; i < 25; i++) {
      AtomicInteger count = new AtomicInteger();
      reads.add(count);
      inner.add(new Failure.Route(i, new Failure("HTTP", "NOT_FOUND", 404, null, () -> {
        count.incrementAndGet();
        return null;
      }, null, List.of(), List.of())));
    }
    Failure twiceRetried = retried(retried(composite(inner)));
    Decision.Answer answer = decision.decide(composite(List.of(new Failure.Route(0, twiceRetried))));

    assertEquals(404, answer.status());
    List<?> causes = (List<?>) answer.problem().get("causes");
    assertEquals(20, causes.size());
    assertEquals(5, answer.problem().get("causes_omitted"));
    for (int i = 0; i < 20; i++) {
      assertEquals(i, ((Map<?, ?>) causes.get(i)).get("route"));
      assertEquals(404, ((Map<?, ?>) causes.get(i)).get("status"));
    }
    for (int i = 0; i < 25; i++) {
      assertEquals(i < 20 ? 1 : 0, reads.get(i).get(), "child " + i);
    }
  }

  private static Failure composite(List<Failure.Route> children) {
    return new Failure("MULE", "COMPOSITE_ROUTING", null, null, () -> null, null, List.of(), children);
  }

  private static Failure retried(Failure last) {
    return new Failure("MULE", "RETRY_EXHAUSTED", null, null, () -> null, null, List.of(last), List.of());
  }

  private String retryAfter(String received) {
    return decision.decide(new Failure("HTTP", "SERVICE_UNAVAILABLE", 503, received, () -> null, null,
        List.of(), List.of())).retryAfter();
  }

  @Test
  @DisplayName("Malformed Retry-After")
  void sendsOnlyDeltaSecondsOrAnHttpDate() {
    for (String valid : List.of("0", "30", "9999999999", "Sun, 06 Nov 1994 08:49:37 GMT",
        "Sunday, 06-Nov-94 08:49:37 GMT", "Sun Nov  6 08:49:37 1994")) {
      assertEquals(valid, retryAfter(valid));
    }
    for (String invalid : List.of("", "soon", "-1", "1.5", "12345678901", " 30", "30, 60", "30\r\nX-Injected: 1",
        "Mon, 06 Nov 1994 08:49:37 GMT", "Sun, 31 Feb 1994 08:49:37 GMT", "1994-11-06T08:49:37Z",
        "Mon, 06 Nov -1994 08:49:37 GMT", "Mon, 06 Nov +10000 08:49:37 GMT", "Mon Nov  6 08:49:37 +10000",
        "Sunday, 06-Nov-1994 08:49:37 GMT", "Sunday, 06-Nov-+94 08:49:37 GMT")) {
      assertNull(retryAfter(invalid), invalid);
    }
  }

  @Test
  void unknownRouteKeysKeepTheOrderOfTheChildren() {
    var first = error("first");
    var second = error("second");
    Map<Object, Object> numbered = new java.util.LinkedHashMap<>();
    numbered.put("2", second);
    numbered.put("0", first);
    assertEquals(List.of(new MuleFailures.Route(0, first), new MuleFailures.Route(2, second)),
        MuleFailures.routes(numbered));

    Map<Object, Object> named = new java.util.LinkedHashMap<>();
    named.put("0", first);
    named.put("orders", second);
    assertEquals(List.of(new MuleFailures.Route(0, first), new MuleFailures.Route(1, second)),
        MuleFailures.routes(named));
  }

  private static org.mule.runtime.api.message.Error error(String name) {
    return (org.mule.runtime.api.message.Error) java.lang.reflect.Proxy.newProxyInstance(
        DecisionTest.class.getClassLoader(), new Class<?>[] {org.mule.runtime.api.message.Error.class},
        (proxy, method, arguments) -> switch (method.getName()) {
          case "equals" -> proxy == arguments[0];
          case "hashCode" -> System.identityHashCode(proxy);
          default -> name;
        });
  }

  @Test
  void theHttpExecutionsStayBounded() {
    HttpSources sources = new HttpSources(10);
    for (int i = 0; i < 1000; i++) {
      sources.started("event-" + i, "main");
    }
    assertTrue(sources.size() <= 10);
    assertTrue(sources.isHttp("event-999_1_2"));
    assertFalse(sources.isHttp("event-0"));
    sources.ended("event-999", "other");
    assertTrue(sources.isHttp("event-999"));
    sources.ended("event-999", "main");
    assertFalse(sources.isHttp("event-999"));
  }
}
