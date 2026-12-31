package p;
import java.lang.annotation.*;
import java.lang.annotation.Target;
interface Decl extends Annotation {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
