package demo;

import org.springframework.web.servlet.function.RequestPredicates;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The #267 Router DSL canonical shape: a @Bean method returning
 * RouterFunction, registering a method-referenced handler. The
 * handler member (demo.DemoHandler#handle) is a runtime entrypoint
 * the adapter must declare (the FALSE_SILENCE surface registry-c
 * closes).
 */
@Configuration
public class RouteConfig {

  private final DemoHandler handler = new DemoHandler();

  @Bean
  public RouterFunction<String> routes() {
    return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);
  }
}
