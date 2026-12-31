package p;
import static java.lang.annotation.ElementType.TYPE_USE;
import p2.*;
class Child extends Base {
  @java.lang.annotation.Target(TYPE_USE) @interface Mark {}
}
