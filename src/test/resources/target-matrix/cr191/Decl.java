package p;
import java.lang.annotation.*;
abstract class Decl implements Retention {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
