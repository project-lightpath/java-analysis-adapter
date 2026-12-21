package jakarta.inject;

/** Test-lane stub at the canonical Jakarta JSR-330 FQN (Spring 6.1
 *  supplies a deferred resolver for jakarta.inject.Provider injection
 *  points exactly like the javax form). */
public interface Provider<T> {
  T get();
}
