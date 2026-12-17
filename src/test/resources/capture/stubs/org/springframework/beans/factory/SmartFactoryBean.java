package org.springframework.beans.factory;

/**
 * Behavioral stub of Spring's SmartFactoryBean (PLAN-269 CR3): only eager
 * SmartFactoryBean products are created at context refresh; a non-eager
 * factory's product creation is unobservable without an inbound edge.
 */
public interface SmartFactoryBean<T> extends FactoryBean<T> {

  boolean isEagerInit();
}
