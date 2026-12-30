package p;
import p2.Base;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
class MarkHolder extends Base {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
