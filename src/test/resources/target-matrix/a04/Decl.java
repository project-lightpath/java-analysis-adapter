package p;
import java.lang.annotation.ElementType;
@java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
@interface Target { java.lang.annotation.ElementType[] value(); }
@Target(ElementType.TYPE_USE) @interface Mark {}
