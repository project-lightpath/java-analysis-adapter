package p2;
public class Outer {
  public static class Inner {
    public @interface Target { java.lang.annotation.ElementType[] value(); }
  }
  void broken() { int x = ; }
}
