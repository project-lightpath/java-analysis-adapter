package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.inject.Vetoed;

/**
 * Recorded residual (#94, restated in #159): the Vert.x transformer adds a
 * scope unconditionally but Arc honors the veto, so the class is not a bean.
 * The adapter has no @Vetoed handling (zero matches in src/main) and the
 * auto-add-scope evidence keys on the mechanism + Arc shape only, so the
 * fact still emits — pinned here as a visible over-approximation.
 */
@Vetoed
public class VetoedConsumer {
  @ConsumeEvent("orders")
  public void onEvent(String message) { }
}
