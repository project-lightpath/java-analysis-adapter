package p;
import java.lang.annotation.Target;
public class Decl extends Thread {
  @Target(java.lang.annotation.ElementType.TYPE_USE) @interface Mark {}
}
