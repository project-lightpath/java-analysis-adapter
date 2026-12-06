package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** K1 (nested leg): abstract static-nested class with the same pairwise shape. */
public class Nesting {
  @ApplicationScoped
  public abstract static class Nested {
    @Scheduled(every = "5s")
    public void nestedInstanceTick() { }

    @Scheduled(every = "5s")
    public static void nestedStaticTick() { }
  }
}
