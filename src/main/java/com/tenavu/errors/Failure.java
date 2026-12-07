/*
 * What the decision reads of one Mule error. Why: the decision is plain Java over this record,
 * so the contract's vectors and the unit tests need no runtime. MuleFailures builds it.
 */
package com.tenavu.errors;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * One error. {@code status} is the called system's response status, null when none arrived.
 * {@code lowerProblem} reads that response's problem+json body and gives null when it is not one
 * or cannot be read. {@code raiseMessage} is set only when the failing component is a
 * raise-error. {@code children} are a composite's routes, {@code suppressed} what a retry gave
 * up on.
 */
record Failure(String namespace, String identifier, Integer status, String retryAfter,
    Supplier<Map<String, Object>> lowerProblem, String raiseMessage, List<Failure> suppressed,
    List<Route> children) {

  /** A failed route or element of a composite, with its index. */
  record Route(int index, Failure failure) {
  }

  String type() {
    return namespace + ":" + identifier;
  }

  boolean isComposite() {
    return "MULE".equals(namespace) && "COMPOSITE_ROUTING".equals(identifier);
  }

  boolean isRetry() {
    return "RETRY_EXHAUSTED".equals(identifier) && !suppressed.isEmpty();
  }
}
