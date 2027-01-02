package p;
import java.lang.annotation.*;
class Holder {
  enum ElementType { TYPE_USE }
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
