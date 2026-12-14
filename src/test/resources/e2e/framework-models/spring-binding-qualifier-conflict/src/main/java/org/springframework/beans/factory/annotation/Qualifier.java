package org.springframework.beans.factory.annotation;

/** Fixture-declared stub at the canonical Spring FQN (no runtime vendored). */
public @interface Qualifier {
  String value() default "";
}
