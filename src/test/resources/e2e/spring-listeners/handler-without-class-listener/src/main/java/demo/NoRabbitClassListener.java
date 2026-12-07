package demo;

import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.stereotype.Component;

@Component
public class NoRabbitClassListener {

  @RabbitHandler
  public void onRabbit(String message) { }
}
