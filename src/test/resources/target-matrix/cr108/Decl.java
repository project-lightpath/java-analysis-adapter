package p;
import bases.*;
import java.lang.annotation.*;
public class Decl extends AnnotationFormatError {
  @Target({ElementType.TYPE_USE}) @interface Mark {}
}
