package demo;

import io.quarkus.vertx.ConsumeEvent;

/** E17f: multi-level static nesting. */
public class MultiLevelNesting {
  public static class Middle {
    public static class Inner {
      @ConsumeEvent("orders")
      public void onEvent(String message) { }
    }
  }
}
