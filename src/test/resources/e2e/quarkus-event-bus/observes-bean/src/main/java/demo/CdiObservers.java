package demo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;

/** Q1/Q2/K8: canonical @Observes on a CDI bean; arguments survive extraction. */
@ApplicationScoped
public class CdiObservers {
  void onEvent(@Observes Object event) { }

  void onPhase(@Observes(during = TransactionPhase.IN_PROGRESS) Object event) { }
}
