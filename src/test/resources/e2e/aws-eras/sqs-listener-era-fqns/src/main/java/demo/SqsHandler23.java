package demo;

import io.awspring.cloud.messaging.listener.annotation.SqsListener;
import org.springframework.stereotype.Component;

@Component
public class SqsHandler23 {

  @SqsListener("orders")
  public void onSqs(String message) { }
}
