package demo;

public class App {
  public String load() throws Exception {
    Class<?> clazz = Class.forName("demo.LateBound");
    LateBound instance = (LateBound) clazz.getDeclaredConstructor().newInstance();
    return instance.value();
  }
}
