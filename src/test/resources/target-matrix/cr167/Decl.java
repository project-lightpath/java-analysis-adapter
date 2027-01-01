package p;
import java.lang.annotation.*;
class Outer {
  @interface Target { ElementType[] value(); String need(); }
  static class Decl implements p2.I {
    @Target(ElementType.TYPE_USE) @interface Mark {}
  }
}
