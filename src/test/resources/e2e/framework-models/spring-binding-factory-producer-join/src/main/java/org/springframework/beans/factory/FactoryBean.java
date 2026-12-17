package org.springframework.beans.factory;

public interface FactoryBean<T> {

  Object getObject() throws Exception;

  Class<?> getObjectType();

  boolean isSingleton();
}
