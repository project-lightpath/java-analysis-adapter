package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.inject.Vetoed;

/**
 * FIXED by #159 Part 2 (K44; PLAN-159 P2.2a): a canonical @Vetoed class is
 * never an Arc bean candidate (BeanDeployment.findBeans candidate-loop veto
 * skip, arc-processor 3.40.1 javap), so the Vert.x transformer's
 * unconditionally added @Singleton is moot and the consumer never registers.
 * The scenario previously pinned the pre-fix emission as a visible
 * documented over-approximation; the veto arm of isArcBeanClassShape closes
 * it — the deliberate, visible change the pin existed to force.
 */
@Vetoed
public class VetoedConsumer {
  @ConsumeEvent("orders")
  public void onEvent(String message) { }
}
