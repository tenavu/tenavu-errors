/*
 * The checksums a detector may ask for. Why: a match that fails its check is left alone.
 * Copied from tenavu-logger; the contract's vectors keep the two in step.
 */
package com.tenavu.errors.internal.mask;

/** Contract section 2, "Checksums". */
final class Checksums {

  private Checksums() {
  }

  /** The decimal digits {@code 0-9} of a match, in order; other characters are dropped. */
  static String digits(String match) {
    StringBuilder out = new StringBuilder(match.length());
    for (int i = 0; i < match.length(); i++) {
      char c = match.charAt(i);
      if (c >= '0' && c <= '9') {
        out.append(c);
      }
    }
    return out.toString();
  }

  static boolean luhn(CharSequence digits) {
    if (digits.length() == 0) {
      return false;
    }
    int sum = 0;
    boolean twice = false;
    for (int i = digits.length() - 1; i >= 0; i--) {
      int d = digits.charAt(i) - '0';
      if (twice) {
        d = d * 2 > 9 ? d * 2 - 9 : d * 2;
      }
      sum += d;
      twice = !twice;
    }
    return sum % 10 == 0;
  }

  /** The IBAN check: first four characters moved to the end, letters as 10 to 35, mod 97 is 1. */
  static boolean mod97(String text) {
    String match = text.indexOf(' ') < 0 ? text : text.replace(" ", "");
    if (match.length() < 5) {
      return false;
    }
    String moved = match.substring(4) + match.substring(0, 4);
    int rest = 0;
    for (int i = 0; i < moved.length(); i++) {
      int value = Character.digit(moved.charAt(i), 36);
      if (value < 0) {
        return false;
      }
      rest = (rest * (value > 9 ? 100 : 10) + value) % 97;
    }
    return rest == 1;
  }
}
