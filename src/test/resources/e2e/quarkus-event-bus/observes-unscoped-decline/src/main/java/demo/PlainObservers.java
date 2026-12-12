package demo;

import jakarta.enterprise.event.Observes;

/**
 * Q5: canonical @Observes on a non-bean. The adapter's auto-add-scope bean
 * evidence keys on the ConsumeEvent and (since #238 item 2, K107) the
 * instance-@Scheduled promotions, so an observer-only unscoped class
 * declines.
 */
public class PlainObservers {
  void onEvent(@Observes Object event) { }
}
