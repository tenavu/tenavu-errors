/*
 * The words of a status: its RFC 9110 phrase, and the slug, title and default detail the
 * contract gives (section 3, "Titles", "Slugs", "Default details"). Why: the default table, the
 * application's rows and the composite all take them from one place.
 */
package com.tenavu.errors;

import java.util.Locale;
import java.util.Map;

/** Status vocabulary. */
final class Statuses {

  static final String CLIENT_ERROR = "client-error";
  private static final String CLIENT_ERROR_TITLE = "Client error";

  private static final Map<Integer, String> PHRASES = Map.ofEntries(
      Map.entry(400, "Bad Request"), Map.entry(401, "Unauthorized"), Map.entry(402, "Payment Required"),
      Map.entry(403, "Forbidden"), Map.entry(404, "Not Found"), Map.entry(405, "Method Not Allowed"),
      Map.entry(406, "Not Acceptable"), Map.entry(407, "Proxy Authentication Required"),
      Map.entry(408, "Request Timeout"), Map.entry(409, "Conflict"), Map.entry(410, "Gone"),
      Map.entry(411, "Length Required"), Map.entry(412, "Precondition Failed"),
      Map.entry(413, "Content Too Large"), Map.entry(414, "URI Too Long"),
      Map.entry(415, "Unsupported Media Type"), Map.entry(416, "Range Not Satisfiable"),
      Map.entry(417, "Expectation Failed"), Map.entry(421, "Misdirected Request"),
      Map.entry(422, "Unprocessable Content"), Map.entry(426, "Upgrade Required"),
      Map.entry(500, "Internal Server Error"), Map.entry(501, "Not Implemented"), Map.entry(502, "Bad Gateway"),
      Map.entry(503, "Service Unavailable"), Map.entry(504, "Gateway Timeout"),
      Map.entry(505, "HTTP Version Not Supported"));

  /** The five slugs that are not their status's phrase. */
  private static final Map<Integer, Map.Entry<String, String>> NAMED = Map.of(
      400, Map.entry("invalid-request", "Invalid request"), 500, Map.entry("internal", "Internal error"),
      502, Map.entry("upstream-error", "Upstream error"),
      503, Map.entry("upstream-unavailable", "Upstream unavailable"),
      504, Map.entry("upstream-timeout", "Upstream timeout"));

  private static final Map<String, String> DETAILS = Map.of(
      "invalid-request", "The request is not valid. Check it against the API's definition.",
      "internal", "The application could not complete the request. Report it with the correlationId.",
      "upstream-error", "A system this API depends on failed.",
      "upstream-unavailable", "A system this API depends on is not available. Try again later.",
      "upstream-timeout", "A system this API depends on did not answer in time.");
  private static final String OTHER_DETAIL = "The request was not completed: the status and the title say why.";

  private Statuses() {
  }

  /** The default slug of a status. */
  static String slug(int status) {
    Map.Entry<String, String> named = NAMED.get(status);
    if (named != null) {
      return named.getKey();
    }
    String phrase = PHRASES.get(status);
    if (phrase != null) {
      return phrase.toLowerCase(Locale.ROOT).replace(' ', '-');
    }
    return status < 500 ? CLIENT_ERROR : "server-error";
  }

  /** The title of a status under its default slug. */
  static String title(int status) {
    Map.Entry<String, String> named = NAMED.get(status);
    return named != null ? named.getValue() : ownTitle(status);
  }

  /** The title of a row with a slug of its own and none given. */
  static String ownTitle(int status) {
    String phrase = PHRASES.get(status);
    return phrase != null ? phrase : status < 500 ? CLIENT_ERROR_TITLE : "Server error";
  }

  static String detail(String slug) {
    return DETAILS.getOrDefault(slug, OTHER_DETAIL);
  }

  /**
   * The status a default slug stands for; 0 for client-error, which serves every 4xx without a
   * phrase, and null for a slug that is not a default one.
   */
  static Integer statusOfDefault(String slug) {
    if (CLIENT_ERROR.equals(slug)) {
      return 0;
    }
    for (int status = 400; status < 600; status++) {
      if (status != 408 && PHRASES.containsKey(status) && slug.equals(slug(status))) {
        return status;
      }
    }
    return null;
  }

  static boolean isClientErrorStatus(int status) {
    return status >= 400 && status < 500 && !PHRASES.containsKey(status);
  }
}
