package demo;

import org.springframework.stereotype.Component;

@Component
public class AuditLog {

  public void record(String event) {
    System.out.println(event);
  }
}
