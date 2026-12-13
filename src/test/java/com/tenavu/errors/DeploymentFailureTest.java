/*
 * What stops a deployment is raised by the configuration's initialisation, with a message that names
 * the connector. tenavu/tenavu-tests shows a runtime refusing the application. Also what a
 * deployment that succeeds does before the first failure.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mule.runtime.api.component.ConfigurationProperties;
import org.mule.runtime.api.lifecycle.InitialisationException;
import org.mule.runtime.api.notification.NotificationListenerRegistry;
import org.mule.runtime.core.api.MuleContext;
import org.mule.runtime.core.api.extension.ExtensionManager;

class DeploymentFailureTest {

  @TempDir
  Path directory;

  private static <T> T stub(Class<T> type, String method, java.util.function.Function<Object[], Object> answer) {
    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
        (proxy, called, arguments) -> called.getName().equals(method) ? answer.apply(arguments) : null));
  }

  private static TenavuErrorsConfig config(Map<String, String> properties) {
    TenavuErrorsConfig config = new TenavuErrorsConfig();
    config.properties = stub(ConfigurationProperties.class, "resolveStringProperty",
        arguments -> Optional.ofNullable(properties.get((String) arguments[0])));
    return config;
  }

  private static void assertStops(TenavuErrorsConfig config, String message) {
    InitialisationException e = assertThrows(InitialisationException.class, config::initialise);
    assertTrue(e.getMessage().contains(message), e.getMessage());
  }

  @Test
  @DisplayName("Missing environment name")
  void missingEnvironment() {
    assertStops(config(Map.of()), "tenavu-errors: tenavu.environment.name is not set");
  }

  @Test
  @DisplayName("A deployment prepares the handling")
  void preparesTheHandling() throws Exception {
    List<String> decided = new ArrayList<>();
    TenavuErrorsConfig config = new TenavuErrorsConfig() {
      @Override
      ErrorHandling handling(Settings settings, ErrorTable table) {
        Decision decision = new Decision(settings, table);
        return new ErrorHandling(settings, failure -> {
          decided.add(failure.type());
          return decision.decide(failure);
        }, new RecordingLogger(false), new RecordingLogger(false));
      }
    };
    config.properties = config(Map.of(Settings.ENVIRONMENT, "test")).properties;
    ExtensionManager extensions = stub(ExtensionManager.class, "getExtensions", arguments -> Set.of());
    ClassLoader loader = getClass().getClassLoader();
    config.muleContext = MuleContext.class.cast(Proxy.newProxyInstance(loader, new Class<?>[] {MuleContext.class},
        (proxy, called, arguments) -> switch (called.getName()) {
          case "getExecutionClassLoader" -> loader;
          case "getExtensionManager" -> extensions;
          default -> null;
        }));
    config.notifications = stub(NotificationListenerRegistry.class, "none", arguments -> null);
    config.initialise();
    assertEquals(List.of("HTTP:INTERNAL_SERVER_ERROR"), decided);
  }

  @Test
  @DisplayName("Invalid table")
  void invalidTable() throws IOException {
    Path table = Files.createDirectories(directory.resolve("tenavu")).resolve("errors.yaml");
    Files.writeString(table, "tenavu_errors: 1\nrows: {\"ORDERS:LATE\": {status: 408, slug: late}}\n");
    try (URLClassLoader loader = new URLClassLoader(new URL[] {directory.toUri().toURL()}, null)) {
      TenavuErrorsConfig config = config(Map.of(Settings.ENVIRONMENT, "test"));
      config.muleContext = stub(MuleContext.class, "getExecutionClassLoader", arguments -> loader);
      assertStops(config,
          "tenavu-errors: tenavu/errors.yaml: row ORDERS:LATE: status must be from 400 to 599 and not 408");
    }
  }
}
