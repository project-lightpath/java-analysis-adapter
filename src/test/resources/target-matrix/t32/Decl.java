package p;
import java.lang.annotation.ElementType;
@interface MyTarget { java.lang.annotation.ElementType[] value(); }
@MyTarget(java.lang.annotation.ElementType.TYPE_USE) @interface Mark {}
