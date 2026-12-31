package p;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
import java.util.*;
abstract class Decl implements Runnable {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
