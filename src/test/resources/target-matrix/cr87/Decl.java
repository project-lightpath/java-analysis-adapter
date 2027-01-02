package p;
import java.lang.annotation.*;
class Decl extends P {
  static class Owner extends Base {
    @Target(ElementType.TYPE_USE) @interface Mark {}
  }
}
