/*
 * Declares the error types of tenavu-errors:read-composite. Why: the SDK asks an operation to name
 * what it may raise.
 */
package com.tenavu.errors;

import java.util.Set;

import org.mule.runtime.extension.api.annotation.error.ErrorTypeProvider;
import org.mule.runtime.extension.api.error.ErrorTypeDefinition;

/** The provider the operation names. */
public class CompositeErrorTypes implements ErrorTypeProvider {

  @Override
  @SuppressWarnings("rawtypes")
  public Set<ErrorTypeDefinition> getErrorTypes() {
    return Set.of(CompositeErrorType.INVALID_COMPOSITE);
  }
}
