package p;
public class Decl {
  public static class q {
    public static class Base {
      public @interface Target { java.lang.annotation.ElementType[] value(); }
    }
  }
  public static class Child extends q.Base {
    @Target(java.lang.annotation.ElementType.TYPE_USE) @interface Mark {}
  }
}
