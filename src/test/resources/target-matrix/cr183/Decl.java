package p;
import java.lang.annotation.*;
abstract class Decl<Target> implements Runnable {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
