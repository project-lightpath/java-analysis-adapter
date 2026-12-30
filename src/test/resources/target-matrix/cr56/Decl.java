package p;
import java.lang.annotation.*;
interface Base {
  @interface Target { ElementType[] value(); }
}
interface Owner extends Base {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
