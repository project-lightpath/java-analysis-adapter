package demo;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

@Controller
public class WsController {

  @MessageMapping("/orders")
  public void onMessage(String payload) { }
}
