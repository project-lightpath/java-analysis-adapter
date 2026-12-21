package jakarta.inject;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Test-lane stub at the canonical Jakarta JSR-330 FQN (Spring 6.1
 *  honors the jakarta Qualifier variant); RUNTIME retention for
 *  reflection. */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER,
    ElementType.TYPE})
public @interface Qualifier {
  String value() default "";
}
