package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Concurrency probe for the e2e compile cache's publish primitive
 * (PLAN-153 step 1): a barrier-asserted two-thread test proving the
 * publish-loser path is a cache hit, deterministically — not via
 * schedule-dependent lane co-scheduling.
 */
class E2eFixtureCompileCacheTest {

  @TempDir Path temp;

  @Test
  void publishAgainstAnExistingEntryTakesThePublishedEntryAsACacheHit() throws Exception {
    E2eFixtureCompileCache cache = new E2eFixtureCompileCache(temp);
    Path first = staged("first", "published-1");
    Path second = staged("second", "published-2");
    Path target = temp.resolve("entry");
    cache.publish(first, target);

    // Both threads stage, meet at the barrier, then attempt to publish onto
    // the already-published target: the barrier guarantees both attempts are
    // live simultaneously, and both must deterministically take the loser
    // path — returning the published entry, never an error.
    CyclicBarrier barrier = new CyclicBarrier(2);
    AtomicReference<Path> firstResult = new AtomicReference<>();
    AtomicReference<Path> secondResult = new AtomicReference<>();
    runTwoPublishers(barrier, () -> firstResult.set(cache.publish(second, target)),
        () -> secondResult.set(cache.publish(staged("third", "published-3"), target)));

    assertEquals(target, firstResult.get(), "a publish onto an existing entry is a cache hit");
    assertEquals(target, secondResult.get(), "both losers must return the published entry");
    assertEquals("published-1", Files.readString(target.resolve("marker.txt")),
        "the published entry's content must be untouched by losing publishers");
  }

  @Test
  void twoRacingPublishersInstallExactlyOneEntry() throws Exception {
    E2eFixtureCompileCache cache = new E2eFixtureCompileCache(temp);
    Path a = staged("a", "raced-a");
    Path b = staged("b", "raced-b");
    Path target = temp.resolve("raced-entry");

    // A true race: whichever publisher's atomic move lands first wins; the
    // other must take the loser path. Both results must agree on the target,
    // and the installed content must be exactly one publisher's.
    CyclicBarrier barrier = new CyclicBarrier(2);
    AtomicReference<Path> aResult = new AtomicReference<>();
    AtomicReference<Path> bResult = new AtomicReference<>();
    runTwoPublishers(barrier, () -> aResult.set(cache.publish(a, target)),
        () -> bResult.set(cache.publish(b, target)));

    assertEquals(target, aResult.get(), "the winner installs the target");
    assertEquals(target, bResult.get(), "the loser returns the published entry");
    String installed = Files.readString(target.resolve("marker.txt"));
    assertTrue(Set.of("raced-a", "raced-b").contains(installed),
        "exactly one publisher's content is installed, got: " + installed);
  }

  @Test
  void sameSourceSetHitsOneCacheEntryAcrossCalls() throws IOException {
    Path sourceRoot = Files.createDirectories(temp.resolve("fixture/src/main/java/demo"));
    Files.writeString(sourceRoot.resolve("App.java"),
        "package demo; class App { int value() { return 1; } }");
    E2eFixtureCompileCache cache = new E2eFixtureCompileCache(temp.resolve("cache"));
    Path first = cache.compiledClasses(sourceRoot, E2eFixtureSupport.fixtureCompilerOptions());
    Path second = cache.compiledClasses(sourceRoot, E2eFixtureSupport.fixtureCompilerOptions());
    assertEquals(first, second, "a repeat compile of the same source set is a cache hit");
    assertTrue(Files.exists(first.resolve("demo/App.class")), "compiled output must be present");
  }

  private Path staged(String name, String marker) throws IOException {
    Path directory = Files.createDirectory(temp.resolve(name));
    Files.writeString(directory.resolve("marker.txt"), marker);
    return directory;
  }

  private interface QuietCall {
    void run() throws Exception;
  }

  private static void runTwoPublishers(CyclicBarrier barrier, QuietCall first, QuietCall second)
      throws Exception {
    CountDownLatch done = new CountDownLatch(2);
    Thread firstThread = new Thread(() -> runQuietly(() -> {
      barrier.await();
      first.run();
      done.countDown();
    }));
    Thread secondThread = new Thread(() -> runQuietly(() -> {
      barrier.await();
      second.run();
      done.countDown();
    }));
    firstThread.start();
    secondThread.start();
    assertTrue(done.await(30, java.util.concurrent.TimeUnit.SECONDS),
        "both publishers must finish");
    firstThread.join();
    secondThread.join();
  }

  private static void runQuietly(QuietCall call) {
    try {
      call.run();
    } catch (Exception error) {
      throw new IllegalStateException("publisher thread failed", error);
    }
  }
}
