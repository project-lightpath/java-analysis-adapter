package demo;

import java.lang.reflect.Proxy;

public class App {

  public String run() {
    Work work =
        (Work)
            Proxy.newProxyInstance(
                Work.class.getClassLoader(),
                new Class<?>[] {Work.class},
                new Handler());
    return work.value();
  }
}
