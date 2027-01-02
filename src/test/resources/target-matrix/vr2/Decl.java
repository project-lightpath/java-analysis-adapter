package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
import static java.lang.annotation.ElementType.TYPE_USE;
@Target({TYPE_USE, ElementType.ANNOTATION_TYPE}) @interface Mark {}
