package p;
import java.lang.annotation.Target;
class Holder {
  static java.lang.annotation.ElementType Target =
      java.lang.annotation.ElementType.TYPE_USE;
  @Target(Target.TYPE_USE) @interface Mark {}
}
