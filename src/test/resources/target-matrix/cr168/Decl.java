package p;
import java.lang.annotation.*;
class Outer {
  @interface Target { ElementType[] value(); String need(); }
  static class Decl implements p2.Empty {
    @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
  }
}
