package minicontainer;

/**
 * A context whose bean-factory lookup FAILS: pins that the caller closes
 * the booted context even when the lookup throws. The CLOSED flag is
 * reset by the lane before each run (the class is loaded in the
 * fixture's private classloader, so the flag is per-run).
 */
public final class ClosableFailingContext {

  public static boolean CLOSED = false;

  public Object getBeanFactory() {
    throw new IllegalStateException("lookup failure probe");
  }

  public void close() {
    CLOSED = true;
  }
}
