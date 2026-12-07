package demo;

import org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationMessageMapping;
import org.springframework.stereotype.Component;

@Component
public class PlainSns {

  @NotificationMessageMapping
  public void onMessage(String message) { }
}
