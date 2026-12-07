package demo;

import jakarta.enterprise.context.ApplicationScoped;
import org.springframework.scheduling.annotation.Scheduled;

/** Q8 (Quarkus leg): the Spring-canonical spelling under a Quarkus scan declines. */
@ApplicationScoped
public class SpringSpelling {
  @Scheduled(fixedRate = 5000)
  void springTick() { }
}
