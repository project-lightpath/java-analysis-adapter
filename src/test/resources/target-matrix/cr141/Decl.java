package p;
import java.lang.Thread;
import java.lang.annotation.*;
public interface Decl extends Thread.UncaughtExceptionHandler {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
