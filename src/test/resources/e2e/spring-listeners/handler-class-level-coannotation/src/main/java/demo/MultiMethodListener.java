package demo;

import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RabbitListener(queues = "orders")
@KafkaListener(topics = "orders", groupId = "g")
public class MultiMethodListener {

  @RabbitHandler
  public void onRabbit(String message) { }

  @KafkaHandler
  public void onKafka(String message) { }
}
