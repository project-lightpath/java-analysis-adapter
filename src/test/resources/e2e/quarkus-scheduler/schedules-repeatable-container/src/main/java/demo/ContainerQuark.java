package demo;

import io.quarkus.scheduler.Scheduled;
import io.quarkus.scheduler.Schedules;
import jakarta.enterprise.context.ApplicationScoped;

/** Q10: the repeatable container emits one fact per method (container parity). */
@ApplicationScoped
public class ContainerQuark {
  @Schedules({@Scheduled(every = "1s"), @Scheduled(every = "1m")})
  void tick() { }
}
