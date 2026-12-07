package demo;

import io.quarkus.vertx.ConsumeEvent;

/** E29: nested record (JLS 8.10 implicitly static). */
public class RecordNesting {
  public record InnerRecord(String id) {
    @ConsumeEvent("orders")
    public void onEvent(String message) { }
  }
}
