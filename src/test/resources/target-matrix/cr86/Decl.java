package p1;
import java.lang.annotation.*;
class Decl extends Base {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
