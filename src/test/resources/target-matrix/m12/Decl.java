package p;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.TYPE_USE;
class Holder {
  class TYPE_USE {}
  @Target(TYPE_USE) @interface Mark {}
}
