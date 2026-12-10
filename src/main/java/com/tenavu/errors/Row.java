/*
 * One row of an error table, with its title and detail resolved. Why: the default table and the
 * application's rows decide with the same shape; two equal rows give the same response, which
 * is what the composite rule asks.
 */
package com.tenavu.errors;

/** A row; {@code code} is null when it has none. */
record Row(int status, String slug, String title, String detail, String code) {

  /** The row of a credential a called system refused (401, 403, 407): the one default row with a code. */
  static Row refusedBelow() {
    Row row = of(500);
    return new Row(row.status(), row.slug(), row.title(), row.detail(), "UPSTREAM_AUTH");
  }

  /** The default table's row for a status. */
  static Row of(int status) {
    String slug = Statuses.slug(status);
    return new Row(status, slug, Statuses.title(status), Statuses.detail(slug), null);
  }
}
