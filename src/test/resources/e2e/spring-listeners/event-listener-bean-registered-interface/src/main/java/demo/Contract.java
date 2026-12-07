package demo;

import org.springframework.context.event.EventListener;

public interface Contract {

  @EventListener
  void onEvent(Object event);
}
