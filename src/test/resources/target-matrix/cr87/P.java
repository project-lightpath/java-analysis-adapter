package p;
import java.lang.annotation.ElementType;
public class P {
  public static class Base {
    public @interface Target { ElementType[] value(); }
  }
}
