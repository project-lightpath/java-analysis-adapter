package demo;

import io.quarkus.scheduler.Scheduled;

/** K12: static @Scheduled on an enum (raw-index arm, per-kind pin). */
public enum EnumStatic {
  ;

  @Scheduled(every = "5s")
  public static void enumStaticTick() { }
}
