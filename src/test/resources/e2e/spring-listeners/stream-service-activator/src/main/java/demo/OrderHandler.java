package demo;

import org.springframework.cloud.stream.annotation.StreamListener;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.stereotype.Component;

@Component
public class OrderHandler {

  @StreamListener("orders")
  public void onStream(String message) { }

  @ServiceActivator(inputChannel = "input")
  public void onChannel(String payload) { }
}
