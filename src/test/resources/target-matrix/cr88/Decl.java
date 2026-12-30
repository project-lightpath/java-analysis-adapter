package p;
import java.lang.Thread;
import java.lang.annotation.*;
class Decl extends Thread {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
