/*
 * One row of an error table, with its title and detail resolved. Why: the default table and the
 * application's rows decide with the same shape; two equal rows give the same response, which
 * is what the composite rule asks.
 */
package com.tenavu.errors;

/** A row; {@code code} is null when it has none. */
record Row(int status, String slug, String title, String detail, String code) {

  /** The default table's row for a status. */
  static Row of(int status) {
    String slug = Statuses.slug(status);
    return new Row(status, slug, Statuses.title(status), Statuses.detail(slug), null);
  }
}
