package p;
import static java.lang.annotation.ElementType.TYPE_USE;
abstract class Decl implements Runnable {
  @java.lang.annotation.Target(TYPE_USE) @interface Mark {}
}
