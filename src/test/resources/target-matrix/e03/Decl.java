package p;
import java.lang.annotation.Target;
enum ElementType { TYPE_USE, ANNOTATION_TYPE; }
@Target({ElementType.TYPE_USE}) @interface Mark {}
