package p;
import java.lang.annotation.*;
class Decl extends p2.Outer.Mid {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
