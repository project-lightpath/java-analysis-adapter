package demo;

import jakarta.enterprise.event.Observes;

/**
 * Q5: canonical @Observes on a non-bean. The adapter's auto-add-scope bean
 * evidence keys on @ConsumeEvent only (consumeEventAutoAddScopeTypes), so an
 * observer-only unscoped class declines.
 */
public class PlainObservers {
  void onEvent(@Observes Object event) { }
}
