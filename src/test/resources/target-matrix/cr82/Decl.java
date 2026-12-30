package p;
import java.lang.annotation.*;
class MarkHolder<Target> implements p2.Iface {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
