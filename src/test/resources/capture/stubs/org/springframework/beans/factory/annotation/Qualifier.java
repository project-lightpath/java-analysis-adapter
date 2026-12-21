package org.springframework.beans.factory.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Test-lane stub at the canonical Spring FQN, matching Spring 5.3.31's
 *  declaration exactly: {@code @Inherited} (a class-level qualifier is
 *  inherited by subclasses during annotation lookup) with RUNTIME
 *  retention and the field/method/parameter/type/annotation-type
 *  targets. */
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER,
    ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
public @interface Qualifier {

  String value() default "";
}
