package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** K15: record kind through the scheduled gate (pairwise with K11). */
@ApplicationScoped
public record RecordScheduled(String name) {
  @Scheduled(every = "5s")
  public void recordTick() { }
}
