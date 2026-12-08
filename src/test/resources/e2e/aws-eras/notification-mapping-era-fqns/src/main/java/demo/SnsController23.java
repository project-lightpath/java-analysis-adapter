package demo;

import io.awspring.cloud.messaging.endpoint.annotation.NotificationMessageMapping;
import io.awspring.cloud.messaging.endpoint.annotation.NotificationSubscriptionMapping;
import io.awspring.cloud.messaging.endpoint.annotation.NotificationUnsubscribeConfirmationMapping;
import org.springframework.stereotype.Controller;

@Controller
public class SnsController23 {

  @NotificationMessageMapping
  public void onMessage(String message) { }

  @NotificationSubscriptionMapping
  public void onSubscribe() { }

  @NotificationUnsubscribeConfirmationMapping
  public void onUnsubscribe() { }
}
