package demo;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public interface ListenerContract {

  @EventListener
  void onEvent(Object event);
}
