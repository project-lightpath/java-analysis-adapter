package demo;

class App {
  private final Alpha helper = new Alpha();

  static class WorkException extends RuntimeException {
    void work() { }
  }

  void run() {
    try {
      throw new WorkException();
    } catch (WorkException helper) {
      helper.work();
    }
    helper.work();
  }
}
