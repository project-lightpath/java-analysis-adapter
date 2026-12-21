package minicontainer;

/**
 * A context whose bean-factory lookup FAILS: pins that the caller closes
 * the booted context even when the lookup throws. The lookup RECORDS its
 * own execution (LOOKUP_INVOKED) and failure (LOOKUP_FAILED) in static
 * flags so a cell can assert the close ran AFTER a genuinely failing
 * lookup — a skipped or non-throwing lookup leaves them false. All flags
 * are reset by the test before each run (the class is loaded in the
 * fixture's private classloader, so the flags are per-run).
 */
public final class ClosableFailingContext {

  public static boolean CLOSED = false;
  public static boolean LOOKUP_INVOKED = false;
  public static boolean LOOKUP_FAILED = false;

  public Object getBeanFactory() {
    LOOKUP_INVOKED = true;
    LOOKUP_FAILED = true;
    throw new IllegalStateException("lookup failure probe");
  }

  public void close() {
    CLOSED = true;
  }
}
