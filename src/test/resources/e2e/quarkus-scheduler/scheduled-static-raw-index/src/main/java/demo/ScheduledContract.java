package demo;

import io.quarkus.scheduler.Scheduled;

/**
 * E24 (both legs, same fixture): the static method is raw-index collected;
 * the instance (default) method on an interface is a Quarkus build error
 * and declines.
 */
public interface ScheduledContract {
  @Scheduled(every = "5s")
  default void interfaceInstanceTick() { }

  @Scheduled(every = "10s")
  static void interfaceStaticTick() { }
}
