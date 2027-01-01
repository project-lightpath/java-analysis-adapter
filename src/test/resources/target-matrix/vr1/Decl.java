package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
class Holder {
  static Object TYPE_USE;
  @Target({ElementType.TYPE_USE, TYPE_USE}) @interface Mark {}
}
