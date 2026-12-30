package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
class Holder {
  static java.lang.annotation.ElementType f =
      java.lang.annotation.ElementType.TYPE_USE;
  @Target(f.TYPE_USE) @interface Mark {}
}
