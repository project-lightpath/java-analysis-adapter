package demo;

import org.springframework.web.servlet.function.ServerRequest;

/** The method-reference handler target (a selected source unit). */
public class DemoHandler {

  public String handle(ServerRequest request) {
    return "x";
  }
}
