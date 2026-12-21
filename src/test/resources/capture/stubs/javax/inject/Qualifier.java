package javax.inject;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * Test-lane stub at the canonical JSR-330 FQN, matching the canonical
 * declaration exactly (the same JSR-330 file as the jakarta variant): a
 * META-ANNOTATION targeted only at ANNOTATION_TYPE with NO value()
 * member — custom qualifier annotations are annotated WITH it, never
 * named directly on an injection point (Spring 5.3.31's
 * QualifierAnnotationAutowireCandidateResolver honors such custom
 * qualifiers).
 */
@Target(ANNOTATION_TYPE)
@Retention(RUNTIME)
@Documented
public @interface Qualifier {}
