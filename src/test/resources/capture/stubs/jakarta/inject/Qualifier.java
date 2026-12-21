package jakarta.inject;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * Test-lane stub at the canonical Jakarta JSR-330 FQN, matching the
 * canonical declaration exactly (jakarta.inject 2.0.1): a
 * META-ANNOTATION targeted only at ANNOTATION_TYPE with NO value()
 * member — custom qualifier annotations are annotated WITH it
 * ({@code @jakarta.inject.Qualifier public @interface JdbcRepo {}}),
 * never named directly on an injection point.
 */
@Target(ANNOTATION_TYPE)
@Retention(RUNTIME)
@Documented
public @interface Qualifier {}
