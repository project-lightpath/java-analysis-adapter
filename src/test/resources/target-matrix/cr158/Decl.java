package p;
import java.lang.annotation.*;
class Decl implements Runnable {
  public void run() {}
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
