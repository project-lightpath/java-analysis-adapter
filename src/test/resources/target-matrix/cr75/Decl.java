package p;
import java.lang.Thread;
import java.lang.annotation.*;
public class Decl extends Thread {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
