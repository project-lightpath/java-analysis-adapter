package demo;

import jakarta.enterprise.context.ApplicationScoped;

/** K16 (#172): the concrete subclass bean that registers the inherited observer. */
@ApplicationScoped
public class ConcreteChild extends AbstractBase { }
