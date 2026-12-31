package p;
import java.lang.annotation.*;
public class Decl extends Outer.Inner {
  @Target(java.lang.annotation.ElementType.TYPE_USE) @interface Mark {}
}
