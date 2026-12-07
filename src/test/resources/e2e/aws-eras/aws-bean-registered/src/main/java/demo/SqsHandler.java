package demo;

import io.awspring.cloud.sqs.annotation.SqsListener;

public class SqsHandler {

  @SqsListener("orders")
  public void onSqs(String message) { }
}
