/*
 * The minimal error event of contract section 3, "In the log", as one line of JSON. Why: it is
 * built from a fixed list of fields, so nothing of an error's text can reach it; the floor and
 * neutral detectors run on them like on any attribute. The writing is tenavu-logger's: the line
 * is the whole message and the log4j2 thread context is not touched.
 */
package com.tenavu.errors;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;

import com.tenavu.errors.internal.mask.AttributeMasking;
import org.slf4j.Logger;

/** Builds and writes the event. */
final class ErrorEvent {

  static final String LOGGER = "tenavu.logger.error";
  private static final String ERROR_TYPE = "error.type";
  private static final DateTimeFormatter TIME =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

  /** Where the failing processor is; each member null when unknown. */
  record Place(String path, String file, Integer line) {
    static final Place UNKNOWN = new Place(null, null, null);
  }

  /** What an event says of one failure. {@code http} says whether the flow answers over HTTP. */
  record Fields(String correlationId, String errorType, Place place, String problemType, String problemCode,
      int status, boolean http) {
  }

  private ErrorEvent() {
  }

  static String line(Settings settings, Fields fields, Instant now) {
    boolean error = fields.status() >= 500;
    Map<String, Object> event = new LinkedHashMap<>();
    event.put("timestamp", TIME.format(now));
    event.put("severity_text", error ? "ERROR" : "WARN");
    event.put("severity_number", error ? 17 : 13);
    event.put("body", "Error handled");
    event.put("service.name", settings.serviceName());
    put(event, "service.version", settings.serviceVersion());
    event.put("deployment.environment.name", settings.environment());
    event.put("tenavu.contract.version", "1.0");
    event.put("tenavu.correlation_id", fields.correlationId());
    put(event, "tenavu.api.layer", settings.apiLayer());
    event.put("tenavu.trace_point", "error");
    put(event, ERROR_TYPE, fields.errorType());
    put(event, "tenavu.component.path", fields.place().path());
    put(event, "code.file.path", fields.place().file());
    put(event, "code.line.number", fields.place().line());
    put(event, "tenavu.problem.type", fields.problemType());
    put(event, "tenavu.problem.code", fields.problemCode());
    if (fields.http()) {
      event.put("http.response.status_code", fields.status());
    }
    AttributeMasking.Masked masked = AttributeMasking.mask(event);
    Map<String, Object> out = masked.attributes();
    List<String> paths = new ArrayList<>(masked.paths());
    // The schema takes only a Mule error type: a masked one is left out.
    if (paths.contains(ERROR_TYPE)) {
      out.remove(ERROR_TYPE);
    }
    if (!paths.isEmpty()) {
      out.put("tenavu.masked_fields", paths);
    }
    return Json.write(out);
  }

  private static void put(Map<String, Object> event, String key, Object value) {
    if (value != null) {
      event.put(key, value);
    }
  }

  static void write(Logger logger, int status, String line) {
    if (status >= 500) {
      logger.error("{}", line);
    } else {
      logger.warn("{}", line);
    }
  }
}
