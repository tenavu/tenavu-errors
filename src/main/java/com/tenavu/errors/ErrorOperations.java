/*
 * The operations: tenavu-errors:handle, which the shipped handler calls and which never fails, and
 * tenavu-errors:read-composite, which an application calls after a Salesforce composite request.
 * Why: the behaviour is Java and the XML only uses the results.
 */
package com.tenavu.errors;

import org.mule.runtime.api.message.Error;
import org.mule.runtime.api.metadata.TypedValue;
import org.mule.runtime.extension.api.annotation.error.Throws;
import org.mule.runtime.extension.api.annotation.param.Config;
import org.mule.runtime.extension.api.annotation.param.Optional;
import org.mule.runtime.extension.api.annotation.param.display.Placement;
import org.mule.runtime.extension.api.annotation.param.display.Summary;
import org.mule.runtime.extension.api.runtime.parameter.CorrelationInfo;

/** The operations of the extension. */
public class ErrorOperations {

  /**
   * Handles the error of an error handler: returns the status, the problem and the headers for
   * the caller, and writes the error event once for the failure, unless the configuration says the
   * logger writes it.
   *
   * @param config the configuration
   * @param error the error to handle; the default is the current error
   * @param errors what the problem's errors holds: a list of objects with detail and, optionally,
   *        pointer, parameter or header; the default is vars.tenavuErrorList
   * @return status, body (the problem, JSON), headers, answersHttp and firstHandling
   */
  public HandledError handle(@Config TenavuErrorsConfig config, CorrelationInfo correlation,
      @Optional(defaultValue = "#[error]") @Placement(tab = Placement.ADVANCED_TAB)
      @Summary("The error to handle. The default is the current error.") Object error,
      @Optional(defaultValue = "#[vars.tenavuErrorList]") @Placement(tab = Placement.ADVANCED_TAB)
      @Summary("The problem's errors. The default is vars.tenavuErrorList.") TypedValue<Object> errors) {
    MuleFailures failures = config.failures();
    ErrorHandling.Result result = config.handling().handle(
        () -> failures.failure((Error) error),
        () -> failures.origin((Error) error),
        correlation.getCorrelationId(), config.isHttp(correlation.getEventId()),
        () -> errors == null ? java.util.List.of()
            : ApplicationErrors.of(errors.getValue(),
                errors.getDataType().getMediaType().getSubType().toLowerCase(java.util.Locale.ROOT).endsWith("json")));
    return new HandledError(result.status(), result.body(), result.headers(), result.answersHttp(),
        result.firstHandling());
  }

  /**
   * Reads a Salesforce composite response answered with 200: it raises nothing for the failed
   * sub-requests and writes no log, and the application decides what to do.
   *
   * @param config the configuration, whose tables decide each cause
   * @param response the response, parsed or as JSON; the default is the payload
   * @return outcome, causes, causesOmitted and failedStatuses
   */
  @Throws(CompositeErrorTypes.class)
  public CompositeResult readComposite(@Config TenavuErrorsConfig config,
      @Optional(defaultValue = "#[payload]")
      @Summary("The composite response, parsed or as JSON. The default is the payload.") TypedValue<Object> response) {
    return CompositeResponse.read(config.handling().decision(), response == null ? null : response.getValue());
  }
}
