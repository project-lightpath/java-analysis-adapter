package p;
import java.lang.annotation.Target;
import p2.ElementType;
import static java.lang.annotation.ElementType.TYPE_USE;
@Target(ElementType.TYPE_USE) @interface Mark {}
