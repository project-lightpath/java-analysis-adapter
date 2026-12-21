package javax.inject;

/** Test-lane stub at the canonical JSR-330 FQN (Spring 5.3.31 honors the
 *  javax Provider shape for deferred injection). */
public interface Provider<T> {
  T get();
}
