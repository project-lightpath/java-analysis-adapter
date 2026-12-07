package demo;

import jakarta.enterprise.context.ApplicationScoped;

/** Q7: the lookalike must not emit. */
@ApplicationScoped
public class LookalikeQuark {
  @Scheduled(every = "10s")
  void tick() { }
}
