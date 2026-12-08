package demo;

import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.stereotype.Component;

@Component
@demo.RabbitListener(queues = "orders")
public class LookalikeClassListener {

  @RabbitHandler
  public void onRabbit(String message) { }
}
