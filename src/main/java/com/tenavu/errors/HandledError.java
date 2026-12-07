/*
 * What tenavu-errors:handle returns. Why: the SDK needs a declared shape, and the shipped XML
 * reads these three. A public type: its names cannot change after publication.
 */
package com.tenavu.errors;

import java.util.Map;

/** The answer for the caller. */
public class HandledError {

  private final int status;
  private final String body;
  private final Map<String, String> headers;

  HandledError(int status, String body, Map<String, String> headers) {
    this.status = status;
    this.body = body;
    this.headers = headers;
  }

  /** The HTTP status of the answer. */
  public int getStatus() {
    return status;
  }

  /** The problem, as JSON (application/problem+json). */
  public String getBody() {
    return body;
  }

  /** The headers of the answer; empty when there is none. */
  public Map<String, String> getHeaders() {
    return headers;
  }
}
