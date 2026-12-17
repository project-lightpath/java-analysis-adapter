package org.springframework.beans.factory;

/**
 * Behavioral stub of Spring's FactoryBean (PLAN-269 CR3): the harness
 * detects factory-shaped definitions by assignability to this interface
 * and reads product singleton/eagerness semantics from the factory
 * instance. Java-8, RUNTIME retention by way of being an interface the
 * fixture classes implement.
 */
public interface FactoryBean<T> {

  Object getObject() throws Exception;

  Class<?> getObjectType();

  boolean isSingleton();
}
