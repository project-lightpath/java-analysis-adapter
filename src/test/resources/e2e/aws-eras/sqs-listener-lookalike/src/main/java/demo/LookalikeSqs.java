package demo;

import org.springframework.stereotype.Component;

@Component
public class LookalikeSqs {

  @demo.SqsListener("orders")
  public void onSqs(String message) { }
}
