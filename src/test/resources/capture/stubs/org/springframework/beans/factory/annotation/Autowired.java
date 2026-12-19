package org.springframework.beans.factory.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Test-lane stub at the canonical Spring FQN; RUNTIME retention for reflection. */
@Retention(RetentionPolicy.RUNTIME)
public @interface Autowired {

  /** Spring 5.3's required flag (the harness never reads it; fixtures use
   *  it for fidelity, e.g. the generics-as-qualifiers regression H36). */
  boolean required() default true;
}
