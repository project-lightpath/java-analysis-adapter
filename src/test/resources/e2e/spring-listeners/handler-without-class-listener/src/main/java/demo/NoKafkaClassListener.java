package demo;

import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.stereotype.Component;

@Component
public class NoKafkaClassListener {

  @KafkaHandler
  public void onKafka(String message) { }
}
