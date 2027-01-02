package p;
import java.lang.annotation.*;
abstract class Decl implements Thread$UncaughtExceptionHandler {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
