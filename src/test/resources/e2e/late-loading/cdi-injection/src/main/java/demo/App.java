package demo;

import jakarta.inject.Inject;

public class App {
  private final Greeter greeter;

  @Inject
  public App(Greeter greeter) {
    this.greeter = greeter;
  }

  public String greet() {
    return greeter.greet();
  }
}
