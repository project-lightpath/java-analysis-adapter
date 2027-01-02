package p;
import p2.Outer;
public class Decl extends Outer.Inner {
  @Target(java.lang.annotation.ElementType.TYPE_USE) @interface Mark {}
}
