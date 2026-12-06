package demo;

import io.quarkus.scheduler.Scheduled;

/** E27: unscoped non-static member class — the auto-add arm cannot promote it. */
public class InnerScheduled {
  public class Inner {
    @Scheduled(every = "5s")
    public void innerTick() { }
  }
}
