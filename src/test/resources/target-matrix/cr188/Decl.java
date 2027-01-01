package p;
import java.lang.annotation.*;
interface Decl extends Thread$UncaughtExceptionHandler {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
