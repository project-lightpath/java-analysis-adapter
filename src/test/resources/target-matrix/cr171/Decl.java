package p;
import java.lang.annotation.*;
class Decl implements p2.A, p2.B {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
