import java.lang.annotation.*;
class Base {
  @interface Target { ElementType[] value(); }
}
class Decl extends Base {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
