package p;
import java.lang.annotation.*;
interface Decl extends Runnable, I {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
