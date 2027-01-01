package p;
import java.lang.annotation.*;
class Decl implements Runnable {
  public void run() {}
  @Target(value = ElementType.TYPE_USE, need = "x") @interface Mark {}
}
