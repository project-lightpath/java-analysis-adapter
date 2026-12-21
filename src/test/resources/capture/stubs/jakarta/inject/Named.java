package jakarta.inject;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Test-lane stub at the canonical Jakarta JSR-330 FQN (Spring 6.1
 *  honors @Named as a qualifier filter); RUNTIME retention for
 *  reflection. */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER,
    ElementType.TYPE})
public @interface Named {
  String value() default "";
}
