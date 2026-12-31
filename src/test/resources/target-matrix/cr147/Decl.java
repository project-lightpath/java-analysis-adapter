package p;
import java.lang.annotation.*;
public interface Decl extends p2.Outer.Inner {
  @Target(java.lang.annotation.ElementType.TYPE_USE) @interface Mark {}
}
