package demo;

import io.quarkus.scheduler.Scheduled;

/** E33: interface-nested class is auto-add-scope eligible. */
public interface HolderScheduled {
  class Inner {
    @Scheduled(every = "5s")
    public void interfaceNestedTick() { }
  }
}
