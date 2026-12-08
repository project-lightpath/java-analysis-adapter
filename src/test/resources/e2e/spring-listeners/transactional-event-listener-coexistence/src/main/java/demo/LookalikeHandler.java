package demo;

import org.springframework.stereotype.Component;

@Component
public class LookalikeHandler {

  @demo.TransactionalEventListener
  public void onTransaction(Object event) { }
}
