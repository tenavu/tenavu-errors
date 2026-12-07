/*
 * Whether a received Retry-After may be sent on (RFC 9110 section 10.2.3). Why: the value is a
 * called system's text; only delta-seconds or an HTTP-date, in any of its three forms, passes.
 */
package com.tenavu.errors;

import java.time.Year;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class RetryAfter {

  private static final Pattern SECONDS = Pattern.compile("[0-9]{1,10}");

  private RetryAfter() {
  }

  static boolean isValid(String value) {
    if (value == null) {
      return false;
    }
    if (SECONDS.matcher(value).matches()) {
      return true;
    }
    for (DateTimeFormatter form : forms()) {
      try {
        form.parse(value);
        return true;
      } catch (DateTimeParseException e) {
        // Not this form.
      }
    }
    return false;
  }

  /** IMF-fixdate, rfc850-date (its two-digit year is at most 50 years ahead) and asctime-date. */
  private static List<DateTimeFormatter> forms() {
    DateTimeFormatter rfc850 = new DateTimeFormatterBuilder()
        .appendPattern("EEEE, dd-MMM-")
        .appendValueReduced(ChronoField.YEAR, 2, 2, Year.now(ZoneOffset.UTC).getValue() - 49)
        .appendPattern(" HH:mm:ss 'GMT'")
        .toFormatter(Locale.US);
    // appendValue with a width: exactly four digits and no sign, which a "uuuu" pattern would allow.
    DateTimeFormatter fixdate = new DateTimeFormatterBuilder()
        .appendPattern("EEE, dd MMM ")
        .appendValue(ChronoField.YEAR, 4)
        .appendPattern(" HH:mm:ss 'GMT'")
        .toFormatter(Locale.US);
    DateTimeFormatter asctime = new DateTimeFormatterBuilder()
        .appendPattern("EEE MMM ppd HH:mm:ss ")
        .appendValue(ChronoField.YEAR, 4)
        .toFormatter(Locale.US);
    return List.of(strict(fixdate), strict(rfc850), strict(asctime));
  }

  /** Strict: a day that does not exist, or the wrong weekday, is not a date. */
  private static DateTimeFormatter strict(DateTimeFormatter form) {
    return form.withResolverStyle(ResolverStyle.STRICT).withChronology(java.time.chrono.IsoChronology.INSTANCE);
  }
}
