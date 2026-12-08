package demo;

import org.springframework.stereotype.Controller;

@Controller
public class LookalikeWs {

  @demo.MessageMapping("/orders")
  public void onMessage(String payload) { }
}
