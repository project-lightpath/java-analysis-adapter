package org.springframework.beans.factory;

/** Test-lane stub at the canonical Spring FQN (Spring 5.3.31
 *  ObjectFactory: {@code T getObject() throws BeansException} — only an
 *  unchecked exception, so typed fixtures need no throws clause); RUNTIME
 *  retention by way of being an interface the fixture classes implement. */
public interface ObjectFactory<T> {
  T getObject();
}
