package demo;

import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The #267 reactive Router DSL canonical shape (the spike's reactive
 * leg): WebFlux.fn router configuration registering a method-referenced
 * handler.
 */
@Configuration
public class RouteConfig {

  private final DemoHandler handler = new DemoHandler();

  @Bean
  public RouterFunction<String> routes() {
    return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);
  }
}
