package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
class Holder {
  Object field = new Object() {
    class Target {}
  };
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
