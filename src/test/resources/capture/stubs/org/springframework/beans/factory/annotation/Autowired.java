package org.springframework.beans.factory.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Test-lane stub at the canonical Spring FQN (Spring 5.3.31
 *  Autowired); RUNTIME retention for reflection. */
@Retention(RetentionPolicy.RUNTIME)
public @interface Autowired {

  /** Spring 5.3's required flag (fixtures use it for fidelity). */
  boolean required() default true;
}
