package p;
import java.lang.annotation.*;
class Decl extends p2.Mid {
  public void run() {}
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
