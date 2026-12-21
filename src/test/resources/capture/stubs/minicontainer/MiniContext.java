package minicontainer;

/** The context the stub SpringApplication returns: exposes the mini
 *  factory (Spring 5.3.31 ConfigurableApplicationContext#getBeanFactory).
 *  No close() method — the reflective close-after-capture tolerates its
 *  absence, mirroring the reflection-only contract. */
public final class MiniContext {

  private final MiniFactory factory;

  public MiniContext(MiniFactory factory) {
    this.factory = factory;
  }

  public MiniFactory getBeanFactory() {
    return factory;
  }
}
