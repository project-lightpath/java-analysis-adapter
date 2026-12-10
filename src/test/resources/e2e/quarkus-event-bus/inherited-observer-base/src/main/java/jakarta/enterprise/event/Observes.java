package jakarta.enterprise.event;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Fixture stub at the canonical FQN; `during` matches the real CDI signature (Q2 leg). */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface Observes {
  TransactionPhase during() default TransactionPhase.IN_PROGRESS;
}
