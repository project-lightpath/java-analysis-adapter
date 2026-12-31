package p;
import java.lang.annotation.*;
class Holder {
  class Target {}
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
