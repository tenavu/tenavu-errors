/*
 * Reads a Mule error into the records the decision and the event use. Why: the response status,
 * headers and body are the HTTP connector's attributes, not on this extension's class path, and
 * the suppressed errors and the route indexes are only on the runtime's own classes, so they are
 * read by getter name (measured on CE 4.9.0, design.md "Probe results"). What can go wrong: what
 * cannot be read is left out; a body that is not in memory or repeatable is not read.
 */
package com.tenavu.errors;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.mule.runtime.api.component.Component;
import org.mule.runtime.api.component.location.ComponentLocation;
import org.mule.runtime.api.component.location.ConfigurationComponentLocator;
import org.mule.runtime.api.component.location.Location;
import org.mule.runtime.api.message.Error;
import org.mule.runtime.api.message.Message;
import org.mule.runtime.api.metadata.MediaType;
import org.mule.runtime.api.metadata.TypedValue;
import org.mule.runtime.api.streaming.bytes.CursorStreamProvider;
import org.mule.runtime.api.util.MultiMap;

/** The adapter from {@link Error}. */
final class MuleFailures {

  static final int MAX_BODY = 1024 * 1024;
  /** Errors nest a few levels at most. */
  private static final int MAX_DEPTH = 10;

  private final ConfigurationComponentLocator locator;

  MuleFailures(ConfigurationComponentLocator locator) {
    this.locator = locator;
  }

  Failure failure(Error error) {
    return failure(error, 0);
  }

  ErrorHandling.Origin origin(Error error) {
    List<Error> suppressed = suppressed(error);
    Object retried = "RETRY_EXHAUSTED".equals(error.getErrorType().getIdentifier()) && !suppressed.isEmpty()
        ? suppressed.get(0).getCause()
        : null;
    ErrorEvent.Place place = component(error).map(component -> {
      ComponentLocation location = component.getLocation();
      return new ErrorEvent.Place(location.getLocation(), location.getFileName().orElse(null),
          location.getLine().isPresent() ? location.getLine().getAsInt() : null);
    }).orElse(ErrorEvent.Place.UNKNOWN);
    return new ErrorHandling.Origin(
        error.getErrorType().getNamespace() + ":" + error.getErrorType().getIdentifier(),
        error.getCause(), retried, place);
  }

  private Failure failure(Error error, int depth) {
    String namespace = error.getErrorType().getNamespace();
    String identifier = error.getErrorType().getIdentifier();
    Message response = error.getErrorMessage();
    Object attributes = response == null || response.getAttributes() == null
        ? null
        : response.getAttributes().getValue();
    Integer status = getter(attributes, "getStatusCode") instanceof Integer code ? code : null;
    String retryAfter = status != null && getter(attributes, "getHeaders") instanceof Map<?, ?> headers
        ? header(headers, "retry-after")
        : null;
    boolean raised = component(error).map(Component::getIdentifier)
        .filter(id -> "mule".equals(id.getNamespace()) && "raise-error".equals(id.getName()))
        .isPresent();
    List<Failure> suppressed = new ArrayList<>();
    List<Failure.Route> children = new ArrayList<>();
    if (depth < MAX_DEPTH) {
      suppressed(error).forEach(retried -> suppressed.add(failure(retried, depth + 1)));
      if ("COMPOSITE_ROUTING".equals(identifier)) {
        routes(error).forEach((route) -> children.add(new Failure.Route(route.index(),
            failure(route.error(), depth + 1))));
      }
    }
    return new Failure(namespace, identifier, status, retryAfter, () -> problem(response),
        raised ? error.getDescription() : null, suppressed, children);
  }

  record Route(int index, Error error) {
  }

  private static List<Route> routes(Error error) {
    Message message = error.getErrorMessage();
    Object result = message == null ? null : message.getPayload().getValue();
    List<Route> routes = getter(result, "getFailures") instanceof Map<?, ?> failures
        ? routes(failures)
        : new ArrayList<>();
    if (routes.isEmpty()) {
      for (Error child : error.getChildErrors()) {
        routes.add(new Route(routes.size(), child));
      }
    }
    return routes;
  }

  /**
   * The keys of the composite result's failures are the route indexes. When a key is not a number
   * the keys are left aside: the children keep the order they have, numbered by position.
   */
  static List<Route> routes(Map<?, ?> failures) {
    List<Route> routes = new ArrayList<>();
    boolean numbered = failures.keySet().stream().allMatch(key -> String.valueOf(key).matches("[0-9]{1,9}"));
    failures.forEach((key, value) -> {
      if (value instanceof Error child) {
        routes.add(new Route(numbered ? Integer.parseInt(String.valueOf(key)) : routes.size(), child));
      }
    });
    routes.sort(Comparator.comparingInt(Route::index));
    return routes;
  }

  private static List<Error> suppressed(Error error) {
    List<Error> errors = new ArrayList<>();
    if (getter(error, "getSuppressedErrors") instanceof List<?> list) {
      list.forEach(entry -> {
        if (entry instanceof Error suppressed) {
          errors.add(suppressed);
        }
      });
    }
    return errors;
  }

  /** The failing component is "location @ application:file:line". */
  private Optional<Component> component(Error error) {
    String failing = error.getFailingComponent();
    if (failing == null) {
      return Optional.empty();
    }
    try {
      int end = failing.indexOf(" @ ");
      String path = (end < 0 ? failing : failing.substring(0, end)).strip();
      return locator.find(Location.builderFromStringRepresentation(path).build());
    } catch (RuntimeException e) {
      return Optional.empty();
    }
  }

  /** The called system's problem, or null. */
  private static Map<String, Object> problem(Message response) {
    try {
      if (response == null) {
        return null;
      }
      TypedValue<Object> payload = response.getPayload();
      MediaType type = payload.getDataType().getMediaType();
      if (!"application".equalsIgnoreCase(type.getPrimaryType())
          || !"problem+json".equalsIgnoreCase(type.getSubType())) {
        return null;
      }
      byte[] bytes = bytes(payload.getValue());
      if (bytes == null || bytes.length > MAX_BODY || !(Json.read(bytes) instanceof Map<?, ?> map)) {
        return null;
      }
      @SuppressWarnings("unchecked")
      Map<String, Object> problem = (Map<String, Object>) map;
      return problem;
    } catch (IOException | RuntimeException e) {
      return null;
    }
  }

  /** Only what is in memory or can be read again: a one-off stream is left to the application. */
  private static byte[] bytes(Object value) throws IOException {
    if (value instanceof String text) {
      return text.getBytes(StandardCharsets.UTF_8);
    }
    if (value instanceof byte[] bytes) {
      return bytes;
    }
    if (value instanceof CursorStreamProvider provider) {
      try (InputStream in = provider.openCursor()) {
        return in.readNBytes(MAX_BODY + 1);
      }
    }
    return null;
  }

  private static String header(Map<?, ?> headers, String name) {
    for (Map.Entry<?, ?> entry : headers.entrySet()) {
      if (entry.getKey() instanceof String key && key.equalsIgnoreCase(name)) {
        Object value = headers instanceof MultiMap<?, ?> ? ((Map<?, ?>) headers).get(key) : entry.getValue();
        String text = value == null ? "" : value.toString();
        // The decision passes on only a well-formed value (RetryAfter).
        return text;
      }
    }
    return null;
  }

  private static Object getter(Object target, String name) {
    if (target == null) {
      return null;
    }
    try {
      Method method = target.getClass().getMethod(name);
      method.setAccessible(true);
      return method.invoke(target);
    } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
      return null;
    }
  }
}
