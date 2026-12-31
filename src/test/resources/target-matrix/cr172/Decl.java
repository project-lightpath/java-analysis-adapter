package p;
import java.lang.annotation.*;
class Decl implements p2.Empty<?> {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
