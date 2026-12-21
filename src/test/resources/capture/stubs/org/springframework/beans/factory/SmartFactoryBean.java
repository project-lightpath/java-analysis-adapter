package org.springframework.beans.factory;

/**
 * Behavioral stub of Spring 5.3.31's SmartFactoryBean: only eager
 * SmartFactoryBean products are created at context refresh
 * (preInstantiateSingletons); a non-eager factory's product creation is
 * unobservable without an inbound dereference edge.
 */
public interface SmartFactoryBean<T> extends FactoryBean<T> {

  /** Spring 5.3.31's default: not eagerly initialized. */
  default boolean isEagerInit() {
    return false;
  }
}
