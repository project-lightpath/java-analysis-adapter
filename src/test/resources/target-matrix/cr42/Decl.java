package p;
import java.lang.annotation.*;
class Outer<Target> extends Base {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
