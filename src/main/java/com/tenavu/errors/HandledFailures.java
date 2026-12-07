/*
 * The failures an event was already written for, by the identity of error.cause. Why: the
 * runtime runs a handler again in the caller of a failed referenced flow, and one failure is one
 * event. Bounded, and weakly referenced so that it keeps no error alive. What can go wrong:
 * beyond the bound the eldest is forgotten, and its next handling writes again.
 */
package com.tenavu.errors;

import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Map;

/** A bounded set of causes, compared by identity. */
final class HandledFailures {

  static final int LIMIT = 10_000;

  private final ReferenceQueue<Object> collected = new ReferenceQueue<>();
  private final Map<Key, Boolean> keys = new LinkedHashMap<>() {
    private static final long serialVersionUID = 1L;

    @Override
    protected boolean removeEldestEntry(Map.Entry<Key, Boolean> eldest) {
      return size() > LIMIT;
    }
  };

  /** Equal only to a key of the same object. */
  private static final class Key extends WeakReference<Object> {
    private final int hash;

    Key(Object cause, ReferenceQueue<Object> queue) {
      super(cause, queue);
      this.hash = System.identityHashCode(cause);
    }

    @Override
    public int hashCode() {
      return hash;
    }

    @Override
    public boolean equals(Object other) {
      if (this == other) {
        return true;
      }
      Object cause = get();
      return cause != null && other instanceof Key key && cause == key.get();
    }
  }

  /** Remembers the cause and says whether it was new. Null is always new. */
  synchronized boolean remember(Object cause) {
    if (cause == null) {
      return true;
    }
    for (Reference<?> gone = collected.poll(); gone != null; gone = collected.poll()) {
      keys.remove(gone);
    }
    Key key = new Key(cause, collected);
    return keys.putIfAbsent(key, Boolean.TRUE) == null;
  }

  synchronized boolean knows(Object cause) {
    return cause != null && keys.containsKey(new Key(cause, null));
  }
}
