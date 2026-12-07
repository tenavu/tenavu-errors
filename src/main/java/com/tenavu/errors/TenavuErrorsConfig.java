/*
 * The global element tenavu-errors:config, declared by the shipped tenavu/errors.xml. Why: the
 * runtime initialises it at deployment, so a wrong property or table stops the deployment
 * rather than the first failure. What can go wrong: the deployment fails with a message that
 * names the property or the file.
 */
package com.tenavu.errors;

import javax.inject.Inject;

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

  private final HttpSources sources = new HttpSources();
  private PipelineMessageNotificationListener<PipelineMessageNotification> listener;
  private volatile ErrorHandling handling;
  private volatile MuleFailures failures;

  @Override
  public void initialise() throws InitialisationException {
    try {
      Settings settings = Settings.of(properties::resolveStringProperty);
      ErrorTable table = ErrorTable.load(muleContext.getExecutionClassLoader()::getResource);
      handling = new ErrorHandling(settings, table, LoggerFactory.getLogger(ErrorEvent.LOGGER),
          LoggerFactory.getLogger(ErrorHandling.class));
    } catch (IllegalArgumentException | IllegalStateException e) {
      throw new InitialisationException(I18nMessageFactory.createStaticMessage("tenavu-errors: " + e.getMessage()),
          e, this);
    }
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
