package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
import static java.lang.annotation.ElementType.TYPE_USE;
@interface MyTarget { java.lang.annotation.ElementType[] value(); }
class Holder {
  @Target(ElementType.TYPE_USE) @interface Mark {}
  @MyTarget(TYPE_USE) @interface Mark2 {}
}
