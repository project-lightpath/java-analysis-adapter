package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** K13: @ApplicationScoped local class (isLocalType filter path). */
public class LocalHolder {
  public void holder() {
    @ApplicationScoped
    class Local {
      @Scheduled(every = "5s")
      public void localTick() { }
    }
  }
}
