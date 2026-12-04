package demo;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class StartupTasks implements CommandLineRunner {

  @Override
  public void run(String... args) {
    System.out.println("started");
  }
}
