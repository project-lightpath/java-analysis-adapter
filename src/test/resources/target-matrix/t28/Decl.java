package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
class Outer {
  static class Target {}
  static class Inner {
    @Target(ElementType.TYPE_USE) @interface Mark {}
  }
}
