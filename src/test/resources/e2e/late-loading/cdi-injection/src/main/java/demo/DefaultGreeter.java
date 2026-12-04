package demo;

import jakarta.inject.Named;

@Named
public class DefaultGreeter implements Greeter {
  @Override
  public String greet() {
    return "hello";
  }
}
