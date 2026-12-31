package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
class Holder {
  static class Target {}
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
