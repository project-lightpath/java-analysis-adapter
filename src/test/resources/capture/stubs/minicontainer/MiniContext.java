package minicontainer;

/** The context the stub SpringApplication returns: exposes the mini factory. */
public final class MiniContext {

  private final MiniFactory factory;

  public MiniContext(MiniFactory factory) {
    this.factory = factory;
  }

  public MiniFactory getBeanFactory() {
    return factory;
  }
}
