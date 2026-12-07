/*
 * The environment properties the connector reads. Why: plain Java, so a wrong value is tested
 * without a runtime. What can go wrong: a wrong value throws IllegalArgumentException naming
 * the property, which stops the deployment; the message never repeats the value.
 */
package com.tenavu.errors;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/** The parsed properties. */
record Settings(String serviceName, String serviceVersion, String environment, String apiLayer,
    String typeBase, List<String> trustedBases) {

  static final String ENVIRONMENT = "tenavu.environment.name";
  static final String VERSION = "tenavu.service.version";
  static final String LAYER = "tenavu.api.layer";
  static final String TYPE_BASE = "tenavu.errors.type_base";
  static final String TRUSTED = "tenavu.errors.trusted_type_bases";
  static final String DEFAULT_TYPE_BASE = "urn:tenavu:problem:";

  private static final Set<String> LAYERS = Set.of("experience", "process", "system");
  /** The pattern of a problem's type (problem.schema.json). */
  static final Pattern ABSOLUTE = Pattern.compile("^[A-Za-z][A-Za-z0-9+.-]*:.+$");

  static Settings of(Function<String, Optional<String>> property) {
    String environment = property.apply(ENVIRONMENT).orElse("");
    if (environment.isEmpty()) {
      throw new IllegalArgumentException(ENVIRONMENT + " is not set");
    }
    String layer = property.apply(LAYER).orElse("");
    if (!layer.isEmpty() && !LAYERS.contains(layer)) {
      throw new IllegalArgumentException(LAYER + " must be experience, process or system");
    }
    String version = property.apply(VERSION).orElse("");
    return new Settings(property.apply("app.name").filter(name -> !name.isEmpty()).orElse("mule-application"),
        version.isEmpty() ? null : version, environment, layer.isEmpty() ? null : layer,
        typeBase(property.apply(TYPE_BASE).orElse("")), trusted(property.apply(TRUSTED).orElse("")));
  }

  private static String typeBase(String value) {
    if (value.isEmpty()) {
      return DEFAULT_TYPE_BASE;
    }
    try {
      if (new URI(value).isAbsolute() && ABSOLUTE.matcher(value).matches()) {
        return value;
      }
    } catch (URISyntaxException e) {
      // The exception's message repeats the value: the one below does not.
    }
    throw new IllegalArgumentException(TYPE_BASE + " must be an absolute URI");
  }

  private static List<String> trusted(String value) {
    List<String> bases = new ArrayList<>();
    for (String entry : value.split(",")) {
      String base = entry.strip();
      if (base.isEmpty()) {
        continue;
      }
      if (!base.endsWith("/") && !base.endsWith(":")) {
        throw new IllegalArgumentException(TRUSTED + ": every base must end in / or :");
      }
      bases.add(base);
    }
    return List.copyOf(bases);
  }
}
