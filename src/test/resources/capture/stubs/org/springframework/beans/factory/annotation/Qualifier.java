package org.springframework.beans.factory.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Test-lane stub at the canonical Spring FQN; RUNTIME retention for reflection. */
@Retention(RetentionPolicy.RUNTIME)
public @interface Qualifier {

  String value() default "";
}
