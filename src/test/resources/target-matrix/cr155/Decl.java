package p;
import java.lang.annotation.*;
enum Decl implements p2.I {
  X;
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
