package p;
import java.lang.annotation.*;
public class Decl extends Base {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
