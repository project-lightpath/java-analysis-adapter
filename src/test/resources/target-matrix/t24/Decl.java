package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
class MarkHolder {
  java.lang.Object Target;
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
