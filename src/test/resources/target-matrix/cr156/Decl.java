package p;
import java.lang.annotation.*;
record Decl() implements p2.I {
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
