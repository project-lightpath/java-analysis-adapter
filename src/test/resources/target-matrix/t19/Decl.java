package p;
import java.lang.annotation.*;
@interface Mark2 {}
class Holder2 {
  @Target(ElementType.TYPE_USE) @interface Mark {}
}
