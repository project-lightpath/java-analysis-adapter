package demo;

import io.awspring.cloud.sqs.annotation.SqsListener;
import org.springframework.stereotype.Component;

@Component
public class SqsHandler3x {

  @SqsListener("orders")
  public void onSqs(String message) { }
}
