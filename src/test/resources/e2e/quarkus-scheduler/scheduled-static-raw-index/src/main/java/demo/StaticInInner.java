package demo;

import io.quarkus.scheduler.Scheduled;

/** E37: static members are legal in inner and local classes since JEP 395. */
public class StaticInInner {
  public class Inner {
    @Scheduled(every = "5s")
    public static void innerStaticTick() { }
  }

  public void run() {
    class Local {
      @Scheduled(every = "10s")
      public static void localStaticTick() { }
    }
  }
}
