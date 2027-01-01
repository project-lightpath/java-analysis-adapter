package p;
import java.lang.annotation.*;
@Target(ElementType.TYPE_USE) @interface Mark {}
class Broken { void m( { } }
