package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
import static java.lang.annotation.ElementType.TYPE_USE;
@Target(new ElementType[]{TYPE_USE}) @interface Mark {}
