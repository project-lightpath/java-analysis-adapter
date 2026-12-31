package p;
import bases.*;
import other.*;
import java.lang.annotation.*;
class Decl extends Base {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
