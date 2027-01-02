package p;
import java.lang.annotation.*;
class Decl implements I {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
