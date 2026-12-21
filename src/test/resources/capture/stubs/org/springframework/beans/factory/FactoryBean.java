package org.springframework.beans.factory;

/**
 * Behavioral stub of Spring 5.3.31's FactoryBean: the capture harness
 * detects factory-shaped definitions by assignability to this interface
 * and reads product singleton semantics from the factory instance.
 */
public interface FactoryBean<T> {

  Object getObject() throws Exception;

  Class<?> getObjectType();

  boolean isSingleton();
}
