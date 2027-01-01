package p;
import java.lang.annotation.*;
import java.util.*;
class Decl extends ArrayList<String> {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
