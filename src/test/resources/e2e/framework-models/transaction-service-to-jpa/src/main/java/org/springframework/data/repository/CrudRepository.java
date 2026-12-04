package org.springframework.data.repository;

/**
 * Fixture-declared stub at the canonical Spring Data FQN (no runtime
 * vendored). Deliberately does NOT extend {@code Repository}: the contract
 * resolution keys on the canonical FQN, and a stub that itself extends
 * Repository would make the stub interface a repository candidate.
 */
public interface CrudRepository<T, ID> {

  <S extends T> S save(S entity);

  long count();
}
