package jakarta.inject;

/**
 * Test-lane stub at the canonical Jakarta JSR-330 FQN (PR-315 review:
 * Spring 6.1 supplies a deferred resolver for jakarta.inject.Provider
 * injection points exactly like the javax form — H97b).
 */
public interface Provider<T> {
  T get();
}
