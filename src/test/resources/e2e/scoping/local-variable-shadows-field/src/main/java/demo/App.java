package demo;

class App {
  private final Alpha helper = new Alpha();

  void run() {
    helper.work();
    Beta helper = new Beta();
    helper.work();
  }
}
