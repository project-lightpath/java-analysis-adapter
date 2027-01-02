package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
class MarkHolder<ElementType> {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
