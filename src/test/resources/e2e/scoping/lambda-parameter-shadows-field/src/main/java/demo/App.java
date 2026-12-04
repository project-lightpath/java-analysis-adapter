package demo;

import java.util.function.Consumer;

class App {
  private final Alpha helper = new Alpha();

  void run() {
    Consumer<Beta> job = helper -> helper.work();
    job.accept(new Beta());
    helper.work();
  }
}
