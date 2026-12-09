package demo;

import java.util.ServiceLoader;

class App {
  void run() {
    ServiceLoader.load(Provider.class).findFirst()
        .ifPresent(provider -> provider.record());
  }
}
