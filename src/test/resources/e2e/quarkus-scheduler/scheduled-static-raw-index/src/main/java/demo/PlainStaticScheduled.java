package demo;

import io.quarkus.scheduler.Scheduled;

/** E22: static @Scheduled on a non-bean class (raw-index arm). */
public class PlainStaticScheduled {
  @Scheduled(every = "5s")
  public static void plainStaticTick() { }
}
