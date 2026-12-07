package demo;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class TransactionalHandler {

  @TransactionalEventListener
  public void onTransaction(Object event) { }
}
