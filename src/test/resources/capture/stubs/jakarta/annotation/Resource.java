package jakarta.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Test-lane stub at the canonical Jakarta FQN (a non-@Autowired
 *  injection member — @Resource — must abstain); RUNTIME retention for
 *  reflection. */
@Retention(RetentionPolicy.RUNTIME)
public @interface Resource {}
