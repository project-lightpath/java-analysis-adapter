package p;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.*;
@Target({TYPE_USE, ANNOTATION_TYPE}) @interface Mark {}
