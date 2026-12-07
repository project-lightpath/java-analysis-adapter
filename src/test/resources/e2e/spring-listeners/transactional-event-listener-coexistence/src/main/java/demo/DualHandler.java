package demo;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class DualHandler {

  @EventListener
  @TransactionalEventListener
  public void onEvent(Object event) { }
}
