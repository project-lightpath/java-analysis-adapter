package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** K5: concrete bean + instance @Scheduled (bean arm). */
@ApplicationScoped
public class ConcreteScheduled {
  @Scheduled(every = "5s")
  public void concreteBeanTick() { }
}
