package org.springframework.beans.factory;

/** Test-lane stub at the canonical Spring FQN (Spring 5.3.31
 *  ObjectFactory); RUNTIME retention by way of being an interface the
 *  fixture classes implement. */
public interface ObjectFactory<T> {
  T getObject() throws Exception;
}
