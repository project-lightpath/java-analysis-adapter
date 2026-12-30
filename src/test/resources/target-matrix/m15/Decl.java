package p;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.*;
class Holder {
  static java.lang.Object TYPE_USE;
  @Target(TYPE_USE) @interface Mark {}
}
