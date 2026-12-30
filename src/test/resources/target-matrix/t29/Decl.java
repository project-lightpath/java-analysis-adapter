package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
class Holder {
  @interface Target { java.lang.annotation.ElementType[] value(); }
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
