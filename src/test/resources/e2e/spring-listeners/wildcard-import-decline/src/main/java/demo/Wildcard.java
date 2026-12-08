package demo;

import org.springframework.kafka.annotation.*;
import org.springframework.stereotype.Component;

@Component
public class Wildcard {

  @KafkaListener(topics = "orders")
  public void onKafka(String message) { }
}
