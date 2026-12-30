package p;
import java.lang.annotation.*;
class Outer<Target> {
  @interface Target { ElementType[] value(); }
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
