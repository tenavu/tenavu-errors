/*
 * Which running executions came in through an HTTP listener. Why: the event has
 * http.response.status_code only for a flow that answers over HTTP, an operation cannot read
 * its event's source, and a pipeline notification can. Every HTTP request passes here, so there
 * is no lock: two concurrent maps, the older one dropped when the newer fills. What can go
 * wrong: an application that turns pipeline notifications off has events without the status; an
 * execution still running after half the bound of later ones may too.
 */
package com.tenavu.errors;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/** Event ids of the executions of HTTP sources, each with its flow. */
final class HttpSources {

  private static final int LIMIT = 100_000;

  private record Generations(Map<String, String> newer, Map<String, String> older) {
  }

  private final int half;
  private final AtomicReference<Generations> generations =
      new AtomicReference<>(new Generations(new ConcurrentHashMap<>(), new ConcurrentHashMap<>()));

  HttpSources() {
    this(LIMIT);
  }

  HttpSources(int limit) {
    this.half = limit / 2;
  }

  void started(String eventId, String flow) {
    Generations current = generations.get();
    if (current.newer().size() >= half) {
      // Only one thread rotates; the others use what it made.
      generations.compareAndSet(current, new Generations(new ConcurrentHashMap<>(), current.newer()));
      current = generations.get();
    }
    current.newer().put(eventId, flow);
  }

  /** Only the source's own flow ends the execution: a failed referenced flow shares the id. */
  void ended(String eventId, String flow) {
    Generations current = generations.get();
    current.newer().remove(eventId, flow);
    current.older().remove(eventId, flow);
  }

  /** A referenced flow or a route runs under its parent's id followed by _ and digits. */
  boolean isHttp(String eventId) {
    Generations current = generations.get();
    for (String id = eventId; id != null;) {
      if (current.newer().containsKey(id) || current.older().containsKey(id)) {
        return true;
      }
      int cut = id.lastIndexOf('_');
      id = cut < 0 ? null : id.substring(0, cut);
    }
    return false;
  }

  int size() {
    Generations current = generations.get();
    return current.newer().size() + current.older().size();
  }
}
