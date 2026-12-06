package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** E21b: static @Scheduled on a bean-declared type. */
@ApplicationScoped
public class StaticScheduled {
  @Scheduled(every = "5s")
  public static void beanStaticTick() { }
}
