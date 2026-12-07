/*
 * Which running executions came in through an HTTP listener. Why: the event has
 * http.response.status_code only for a flow that answers over HTTP, an operation cannot read
 * its event's source, and a pipeline notification can. What can go wrong: an application that
 * turns pipeline notifications off has events without the status; an execution beyond the bound
 * too.
 */
package com.tenavu.errors;

import java.util.LinkedHashMap;
import java.util.Map;

/** Event ids of the executions of HTTP sources, each with its flow. */
final class HttpSources {

  private static final int LIMIT = 100_000;

  private final Map<String, String> executions = new LinkedHashMap<>() {
    private static final long serialVersionUID = 1L;

    @Override
    protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
      return size() > LIMIT;
    }
  };

  synchronized void started(String eventId, String flow) {
    executions.put(eventId, flow);
  }

  /** Only the source's own flow ends the execution: a failed referenced flow shares the id. */
  synchronized void ended(String eventId, String flow) {
    executions.remove(eventId, flow);
  }

  /** A referenced flow or a route runs under its parent's id followed by _ and digits. */
  synchronized boolean isHttp(String eventId) {
    for (String id = eventId; id != null;) {
      if (executions.containsKey(id)) {
        return true;
      }
      int cut = id.lastIndexOf('_');
      id = cut < 0 ? null : id.substring(0, cut);
    }
    return false;
  }
}
