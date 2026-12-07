package demo;

import org.springframework.cloud.aws.messaging.listener.annotation.SqsListener;
import org.springframework.stereotype.Component;

@Component
public class SqsHandler2x {

  @SqsListener("orders")
  public void onSqs(String message) { }
}
