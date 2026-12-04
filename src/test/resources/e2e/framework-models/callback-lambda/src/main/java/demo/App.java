package demo;

public class App {

  public void run() {
    new AuthGateway().complete(user -> System.out.println(user));
  }
}
