package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
import q.*;
class Decl extends Thread {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
