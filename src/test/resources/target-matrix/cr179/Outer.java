package p2;
public class Outer {
  public static class Mid extends Base2 {
    public @interface Target { java.lang.annotation.ElementType[] value(); String need(); }
  }
}
