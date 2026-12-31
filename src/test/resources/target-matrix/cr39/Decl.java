import java.lang.annotation.*;
@interface Target { ElementType[] value(); }
@Target(ElementType.TYPE_USE) @interface Mark {}
