package p;
import bases.*;
import java.lang.annotation.*;
public class Decl extends Thread {
  @Target({ElementType.TYPE_USE}) @interface Mark {}
}
