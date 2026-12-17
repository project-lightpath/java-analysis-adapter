package demo;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Config {

  @Bean
  public static SingletonDemoFactory widget() {
    return new SingletonDemoFactory();
  }
}
