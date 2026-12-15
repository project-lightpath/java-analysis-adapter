package org.springframework.kafka.annotation;

/** Fixture-declared stub at the canonical Spring Kafka FQN (no runtime vendored). */
public @interface KafkaListener { String[] topics(); String groupId() default ""; }
