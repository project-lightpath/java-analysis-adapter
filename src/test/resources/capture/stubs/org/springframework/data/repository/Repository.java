package org.springframework.data.repository;

/** Test-lane stub at the canonical Spring Data FQN (no runtime vendored),
 *  matching Spring Data 2.7.18's declaration exactly: the marker carries
 *  the type parameters T and ID, so parameterized fixture declarations
 *  ({@code interface UserRepository extends Repository<User, Long> {})
 *  compile while raw marker uses remain valid. The repository-identity
 *  gate keys on assignability to this marker. */
public interface Repository<T, ID> {}
