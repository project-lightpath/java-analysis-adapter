package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
@Target(ElementType.TYPE_USE) @interface Mark {
  @interface Target { java.lang.annotation.ElementType[] value(); }
}
