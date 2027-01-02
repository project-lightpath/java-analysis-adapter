import java.lang.annotation.*;
class Ba\u0073e {
  @interface Target { ElementType[] value(); }
}
class Decl extends Base {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
