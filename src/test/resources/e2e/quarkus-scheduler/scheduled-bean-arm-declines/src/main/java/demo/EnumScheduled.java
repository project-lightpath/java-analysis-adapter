package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** K2: enum + bean-defining annotation + instance @Scheduled declines. */
@ApplicationScoped
public enum EnumScheduled {
  ;

  @Scheduled(every = "5s")
  public void enumTick() { }
}
