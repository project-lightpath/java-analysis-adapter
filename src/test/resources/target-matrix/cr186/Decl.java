package p;
import java.lang.annotation.*;
class Decl extends Thread$State {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
