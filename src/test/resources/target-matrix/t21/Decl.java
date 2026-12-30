package p;
import java.lang.annotation.Target;
class Target {}
@Target(java.lang.annotation.ElementType.TYPE_USE) @interface Mark {}
