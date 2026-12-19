package org.springframework.beans.factory;

/** Test-lane stub at the canonical Spring FQN; RUNTIME retention for reflection. */
public interface ObjectFactory<T> {
  T getObject() throws Exception;
}
