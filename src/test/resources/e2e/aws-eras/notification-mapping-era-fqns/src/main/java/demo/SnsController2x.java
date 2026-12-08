package demo;

import org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationMessageMapping;
import org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationSubscriptionMapping;
import org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationUnsubscribeConfirmationMapping;
import org.springframework.stereotype.Controller;

@Controller
public class SnsController2x {

  @NotificationMessageMapping
  public void onMessage(String message) { }

  @NotificationSubscriptionMapping
  public void onSubscribe() { }

  @NotificationUnsubscribeConfirmationMapping
  public void onUnsubscribe() { }
}
