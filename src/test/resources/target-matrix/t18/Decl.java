package p;
import java.lang.annotation.*;
class Holder {
  @interface Target { ElementType[] value(); }
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
