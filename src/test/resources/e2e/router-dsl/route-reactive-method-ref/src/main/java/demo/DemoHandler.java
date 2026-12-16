package demo;

import org.springframework.web.reactive.function.server.ServerRequest;

/** The method-reference handler target (a selected source unit). */
public class DemoHandler {

  public String handle(ServerRequest request) {
    return "x";
  }
}
