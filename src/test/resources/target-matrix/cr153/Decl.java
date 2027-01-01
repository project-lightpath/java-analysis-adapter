package p;
import java.lang.annotation.*;
interface Decl extends p2.A, p2.B, p2.C {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
