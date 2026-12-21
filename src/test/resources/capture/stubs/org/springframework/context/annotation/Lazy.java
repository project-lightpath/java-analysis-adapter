package org.springframework.context.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Test-lane stub at the canonical Spring FQN (Spring 5.3.31 Lazy);
 *  RUNTIME retention for reflection. */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.CONSTRUCTOR, ElementType.FIELD, ElementType.METHOD,
    ElementType.PARAMETER, ElementType.TYPE})
public @interface Lazy {
  boolean value() default true;
}
