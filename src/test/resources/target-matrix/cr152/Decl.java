package p;
import java.lang.annotation.*;
class Decl extends p2.Base implements p2.I {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
