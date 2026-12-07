package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** K6: static @Scheduled on an abstract bean (raw-index arm, no type filter). */
@ApplicationScoped
public abstract class AbstractStatic {
  @Scheduled(every = "5s")
  public static void abstractStaticTick() { }
}
