package p;
import ext.Base;
import java.lang.annotation.Target;
public class Decl extends Base {
  @Target(java.lang.annotation.ElementType.TYPE_USE) @interface Mark {}
}
