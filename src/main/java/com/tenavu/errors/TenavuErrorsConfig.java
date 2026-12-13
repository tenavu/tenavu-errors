/*
 * The global element tenavu-errors:config, declared by each shipped file. Why: the
 * runtime initialises it at deployment, so a wrong property or table stops the deployment
 * rather than the first failure. What can go wrong: the deployment fails with a message that
 * names the property or the file.
 */
package com.tenavu.errors;

import java.util.Collection;

import javax.inject.Inject;

import org.mule.runtime.api.meta.model.ExtensionModel;
import org.mule.runtime.extension.api.annotation.Expression;
import org.mule.runtime.extension.api.annotation.param.Optional;
import org.mule.runtime.extension.api.annotation.param.Parameter;
import org.mule.runtime.api.meta.ExpressionSupport;
import org.mule.runtime.api.component.ConfigurationProperties;
import org.mule.runtime.api.component.location.ComponentLocation;
import org.mule.runtime.api.component.location.ConfigurationComponentLocator;
import org.mule.runtime.api.i18n.I18nMessageFactory;
import org.mule.runtime.api.lifecycle.Disposable;
import org.mule.runtime.api.lifecycle.Initialisable;
import org.mule.runtime.api.lifecycle.InitialisationException;
import org.mule.runtime.api.notification.NotificationListenerRegistry;
import org.mule.runtime.api.notification.PipelineMessageNotification;
import org.mule.runtime.api.notification.PipelineMessageNotificationListener;
import org.mule.runtime.core.api.MuleContext;
import org.mule.runtime.extension.api.annotation.Configuration;
import org.mule.runtime.extension.api.annotation.Operations;
import org.slf4j.LoggerFactory;

/** Loads and holds what every handling shares. */
@Configuration(name = "config")
@Operations(ErrorOperations.class)
public class TenavuErrorsConfig implements Initialisable, Disposable {

  @Inject
  ConfigurationProperties properties;

  @Inject
  ConfigurationComponentLocator locator;

  /** For the application's class loader, which holds the tables. */
  @Inject
  MuleContext muleContext;

  @Inject
  NotificationListenerRegistry notifications;

  /**
   * True when tenavu-logger writes the error event, as tenavu/errors-with-logger.xml does: the
   * connector then writes none.
   */
  @Parameter
  @Optional(defaultValue = "false")
  @Expression(ExpressionSupport.NOT_SUPPORTED)
  private boolean loggerWritesEvent;

  private final HttpSources sources = new HttpSources();
  private PipelineMessageNotificationListener<PipelineMessageNotification> listener;
  private volatile ErrorHandling handling;
  private volatile MuleFailures failures;

  @Override
  public void initialise() throws InitialisationException {
    try {
      Settings settings = Settings.of(properties::resolveStringProperty);
      ErrorTable table = ErrorTable.load(muleContext.getExecutionClassLoader()::getResource);
      handling = handling(settings, table);
    } catch (IllegalArgumentException | IllegalStateException e) {
      throw new InitialisationException(I18nMessageFactory.createStaticMessage("tenavu-errors: " + e.getMessage()),
          e, this);
    }
    String warning = loggerWarning(loggerWritesEvent,
        muleContext.getExtensionManager().getExtensions().stream().map(ExtensionModel::getName).toList());
    if (warning != null) {
      LoggerFactory.getLogger(ErrorHandling.class).warn(warning);
    }
    handling.prepare();
    failures = new MuleFailures(locator);
    // An anonymous class: the registry reads the notification type from the listener's interface.
    listener = new PipelineMessageNotificationListener<PipelineMessageNotification>() {
      @Override
      public void onNotification(PipelineMessageNotification notification) {
        int action = notification.getAction().getActionId();
        if (action == PipelineMessageNotification.PROCESS_START) {
          String flow = notification.getResourceIdentifier();
          ComponentLocation origin = notification.getEvent().getContext().getOriginatingLocation();
          if (origin != null && (flow + "/source").equals(origin.getLocation())
              && "http".equals(origin.getComponentIdentifier().getIdentifier().getNamespace())) {
            sources.started(notification.getEvent().getContext().getId(), flow);
          }
        } else if (action == PipelineMessageNotification.PROCESS_COMPLETE) {
          sources.ended(notification.getEvent().getContext().getId(), notification.getResourceIdentifier());
        }
      }
    };
    notifications.registerListener(listener);
  }

  /** Apart so that a test can watch what the deployment does with it. */
  ErrorHandling handling(Settings settings, ErrorTable table) {
    return new ErrorHandling(settings, table, LoggerFactory.getLogger(ErrorEvent.LOGGER),
        LoggerFactory.getLogger(ErrorHandling.class), loggerWritesEvent);
  }

  /** What to warn when the shipped file and the presence of the logger do not match, or null. */
  static String loggerWarning(boolean loggerWritesEvent, Collection<String> extensions) {
    boolean logger = extensions.contains("Tenavu Logger");
    if (logger && !loggerWritesEvent) {
      return "tenavu-errors: the application has tenavu-logger; import tenavu/errors-with-logger.xml in place of "
          + "tenavu/errors.xml so that the logger writes the error event";
    }
    if (!logger && loggerWritesEvent) {
      return "tenavu-errors: loggerWritesEvent is true and the application has no tenavu-logger: "
          + "no error event will be written";
    }
    return null;
  }

  @Override
  public void dispose() {
    if (listener != null) {
      notifications.unregisterListener(listener);
    }
  }

  ErrorHandling handling() {
    return handling;
  }

  MuleFailures failures() {
    return failures;
  }

  boolean isHttp(String eventId) {
    return sources.isHttp(eventId);
  }
}
