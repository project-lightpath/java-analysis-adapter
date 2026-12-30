package p;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.TYPE_USE;
@Target(TYPE_USE) @interface Mark {
  int TYPE_USE = 3;
}
