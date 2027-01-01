package p;
import java.lang.annotation.*;
class Decl implements java.io.Serializable {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
