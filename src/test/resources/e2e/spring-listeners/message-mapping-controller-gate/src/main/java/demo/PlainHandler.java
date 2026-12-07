package demo;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Component;

@Component
public class PlainHandler {

  @MessageMapping("/orders")
  public void onMessage(String payload) { }
}
