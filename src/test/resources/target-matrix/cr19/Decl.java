package p;
public class Outer<Target> {
  public static class Inner {
    public @interface Target { java.lang.annotation.ElementType[] value(); }
    @Target({java.lang.annotation.ElementType.TYPE_USE}) @interface Mark {}
  }
}
