package demo;

import other.Helper;

class App {
  void run() {
    Runnable body = () -> {
      class Helper {
        static void work() { }
      }
      Helper.work();
    };
    body.run();
    Helper.work();
  }
}
