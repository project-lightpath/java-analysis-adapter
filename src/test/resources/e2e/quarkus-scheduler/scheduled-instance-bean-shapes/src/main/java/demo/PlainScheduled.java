package demo;

import io.quarkus.scheduler.Scheduled;

/** E21: unscoped plain class + instance @Scheduled (auto-add-scope). */
public class PlainScheduled {
  @Scheduled(every = "5s")
  public void plainTick() { }
}
