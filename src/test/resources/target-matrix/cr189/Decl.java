package p;
import java.lang.annotation.*;
import ext.*;
class Decl extends Thread$State {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
