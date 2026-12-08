package demo;

import io.awspring.cloud.sns.annotation.endpoint.NotificationMessageMapping;
import org.springframework.stereotype.Controller;

@Controller
public class SnsController3x {

  @NotificationMessageMapping
  public void onMessage(String message) { }
}
