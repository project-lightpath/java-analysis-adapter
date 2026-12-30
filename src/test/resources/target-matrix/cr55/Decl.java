package p;
import java.lang.annotation.*;
class Outer {
  static class Base {
    @interface Target { ElementType[] value(); }
  }
  static class Owner extends Base {
    @Target(ElementType.TYPE_USE) @interface Mark {}
  }
}
