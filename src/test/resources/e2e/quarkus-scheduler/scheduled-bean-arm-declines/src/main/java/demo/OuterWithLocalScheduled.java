package demo;

import io.quarkus.scheduler.Scheduled;

/** E22b: local class in an unscoped outer (annotation-check decline path). */
public class OuterWithLocalScheduled {
  public void run() {
    class LocalScheduled {
      @Scheduled(every = "5s")
      public void unscopedLocalTick() { }
    }
  }
}
