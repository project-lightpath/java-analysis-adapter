package p;
import java.lang.annotation.*;
interface Decl extends p2.Iface {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
