/*
 * What tenavu-errors:read-composite returns. A public type: its names cannot change after
 * publication.
 */
package com.tenavu.errors;

import java.util.List;
import java.util.Map;

/** The failed parts of a composite response. */
public class CompositeResult {

  private final String outcome;
  private final List<Map<String, Object>> causes;
  private final int causesOmitted;
  private final List<Integer> failedStatuses;

  CompositeResult(String outcome, List<Map<String, Object>> causes, int causesOmitted, List<Integer> failedStatuses) {
    this.outcome = outcome;
    this.causes = causes;
    this.causesOmitted = causesOmitted;
    this.failedStatuses = failedStatuses;
  }

  /** success, or partial when any sub-request failed. */
  public String getOutcome() {
    return outcome;
  }

  /** At most 20 causes, in response order, as a problem's causes. */
  public List<Map<String, Object>> getCauses() {
    return causes;
  }

  /** How many failed sub-requests have no cause. */
  public int getCausesOmitted() {
    return causesOmitted;
  }

  /** The status of every failed sub-request, as it answered. */
  public List<Integer> getFailedStatuses() {
    return failedStatuses;
  }
}
