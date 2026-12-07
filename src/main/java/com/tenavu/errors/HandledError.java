/*
 * What tenavu-errors:handle returns. Why: the SDK needs a declared shape, and the shipped XML
 * reads them. A public type: its names cannot change after publication.
 */
package com.tenavu.errors;

import java.util.Map;

/** The answer for the caller. */
public class HandledError {

  private final int status;
  private final String body;
  private final Map<String, String> headers;

  private final boolean answersHttp;
  private final boolean firstHandling;

  HandledError(int status, String body, Map<String, String> headers, boolean answersHttp, boolean firstHandling) {
    this.answersHttp = answersHttp;
    this.firstHandling = firstHandling;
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

  /** Whether the execution came in through an HTTP source. */
  public boolean isAnswersHttp() {
    return answersHttp;
  }

  /** Whether this is the handling of the failure that writes its event. */
  public boolean isFirstHandling() {
    return firstHandling;
  }
}
