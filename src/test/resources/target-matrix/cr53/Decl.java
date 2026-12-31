package p;
import a.Base;
import b.Base;
import java.lang.annotation.Target;
public class Decl extends Base {
  @Target(java.lang.annotation.ElementType.TYPE_USE) @interface Mark {}
}
