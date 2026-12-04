package demo;

import java.util.function.Consumer;

class App {
  private final Alpha helper = new Alpha();

  void run(int mode) {
    switch (mode) {
      case 1 -> {
        Beta helper = new Beta();
        Consumer<Beta> job = h -> h.work();
        job.accept(helper);
      }
      default -> helper.work();
    }
    helper.work();
  }
}
