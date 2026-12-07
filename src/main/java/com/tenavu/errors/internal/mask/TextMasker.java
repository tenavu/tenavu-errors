/*
 * The floor and neutral detectors over one string, with the contract's default actions (a PAN
 * keeps its last four digits, anything else becomes [REDACTED]). Why: this connector reads no
 * data policy, so what tenavu-logger's TextMasker takes from one is fixed here. What can go
 * wrong: any failure gives [REDACTED], never the text.
 */
package com.tenavu.errors.internal.mask;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Contract section 2, "Order". */
public final class TextMasker {

  public static final String REDACTED = "[REDACTED]";

  private static final int SHOWN = 4;
  private static final String PAN = "pan";
  private static final String SECRET = "secret";

  private TextMasker() {
  }

  /** A match of one kind, or several overlapping matches merged. */
  private record Span(int start, int end, Set<String> kinds) {
  }

  /** The floor detectors only: the application's own raise-error message, and keys. */
  public static String floor(String text) {
    return mask(text, false);
  }

  /** The floor and the neutral detectors: the values of an event. */
  public static String detect(String text) {
    return mask(text, true);
  }

  private static String mask(String text, boolean withNeutral) {
    try {
      return replace(text, spans(text, withNeutral));
    } catch (RuntimeException | StackOverflowError e) {
      return REDACTED;
    }
  }

  /** Overlapping spans merge, touching spans stay apart. */
  private static List<Span> spans(String text, boolean withNeutral) {
    List<Span> found = new ArrayList<>();
    for (Detector detector : CoreDetectors.SECRETS) {
      detector.find(text).forEach(r -> found.add(span(r, SECRET)));
    }
    if (CoreDetectors.hasDigit(text)) {
      PanScanner.find(text).forEach(r -> found.add(span(r, PAN)));
    }
    if (withNeutral) {
      for (Detector detector : CoreDetectors.NEUTRAL) {
        detector.find(text).forEach(r -> found.add(span(r, detector.id())));
      }
    }
    found.sort(Comparator.comparingInt(Span::start));
    List<Span> merged = new ArrayList<>();
    for (Span next : found) {
      Span last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
      if (last != null && next.start() < last.end()) {
        last.kinds().addAll(next.kinds());
        merged.set(merged.size() - 1,
            new Span(last.start(), Math.max(last.end(), next.end()), last.kinds()));
      } else {
        merged.add(next);
      }
    }
    return merged;
  }

  private static Span span(Detector.Range range, String kind) {
    Set<String> kinds = new LinkedHashSet<>();
    kinds.add(kind);
    return new Span(range.start(), range.end(), kinds);
  }

  private static String replace(String text, List<Span> spans) {
    if (spans.isEmpty()) {
      return text;
    }
    StringBuilder out = new StringBuilder(text.length());
    int copied = 0;
    for (Span span : spans) {
      out.append(text, copied, span.start()).append(replacement(text.substring(span.start(), span.end()), span.kinds()));
      copied = span.end();
    }
    return out.append(text.substring(copied)).toString();
  }

  /** Only a span that is a PAN and nothing else is shown in part. */
  private static String replacement(String match, Set<String> kinds) {
    if (!kinds.equals(Set.of(PAN))) {
      return REDACTED;
    }
    String digits = Checksums.digits(match);
    return digits.length() > SHOWN
        ? "*".repeat(digits.length() - SHOWN) + digits.substring(digits.length() - SHOWN)
        : REDACTED;
  }
}
