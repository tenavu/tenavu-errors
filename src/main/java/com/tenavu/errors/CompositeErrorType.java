/*
 * The error types of tenavu-errors:read-composite. Public names: an application matches them
 * (TENAVU-ERRORS:INVALID_COMPOSITE).
 */
package com.tenavu.errors;

import org.mule.runtime.extension.api.error.ErrorTypeDefinition;

/** What reading a composite response may raise. */
public enum CompositeErrorType implements ErrorTypeDefinition<CompositeErrorType> {
  INVALID_COMPOSITE
}
