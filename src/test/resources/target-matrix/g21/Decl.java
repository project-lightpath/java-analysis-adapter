package p;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.ElementType.FIELD;
@Target(value = TYPE_USE, value = FIELD) @interface Mark {}
