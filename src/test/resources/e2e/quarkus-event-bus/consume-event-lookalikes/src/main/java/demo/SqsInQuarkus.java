package demo;

import io.awspring.cloud.sqs.annotation.SqsListener;
import jakarta.enterprise.context.ApplicationScoped;

/** E19: canonical AWS annotation under a Quarkus scan must not emit. */
@ApplicationScoped
public class SqsInQuarkus {
  @SqsListener("orders")
  public void onSqs(String message) { }
}
