# RESOLUTION-491 — deslop time-in-test dispositions

Closes #491. Plan of record: `docs/plans/PLAN-491.md` (ratified on the
issue, 2027-01-01). Base: origin/main at 028a64b1 (verified merge-base; the branch was cut after #497 landed).

## Verdicts

| Site | Class | Verdict |
|---|---|---|
| `AnalysisManifestTest::write` (:405) | `nanoTime` as unique-name generator | FIXED — `Files.createTempFile(temp, "manifest-", ".json")` |
| `JavacResolverAccuracyHarness::measure` (:161,:168,:180) | elapsed+peak-heap measurement; sleep is sampler cadence, awaited work synchronous | BY-DESIGN, unchanged |
| `SeekableZipBoundednessProbe::main` (:35,:44,:49) | scanMs/peakUsed CLI probe; synchronous inline scan | BY-DESIGN, unchanged |
| `WsQualifiedAnnotationNameTest::malformedImportLinesFailClosedAndStayVisible` (:984,:988,:994,:997) | complexity-class guard (`< 5s` over two 100k inputs) under `@Timeout(30)` | BY-DESIGN, unchanged |

## Receipts

- S1 consumer enumeration: 19 call sites
  (AnalysisManifestTest.java:33,63,84,95,105,112,126,141,156,165,178,
  206,226,246,264,287,304,322,339), every one passing the path to
  `AnalysisManifest.load`/`assertThrows`; none depend on the filename
  shape; no test globs or counts files in the `@TempDir`. The fix
  strictly improves uniqueness (nanoTime collisions on coarse clocks;
  `bothR1Relationships` calls write() 4x in one cell).
- S4 headroom (scratch program, same package, outside the tree,
  2027-01-01; worst cold round vs the cell's 5000ms bound = 92x):

  ```
  round 1: trimMs=42.94 collapseMs=10.88 sumMs=53.82 (bound=5000ms, sizes a=0 b=1)
  round 2: trimMs=18.09 collapseMs= 4.67 sumMs=22.76
  round 3: trimMs= 3.35 collapseMs= 3.24 sumMs= 6.60
  ```

  `a` = entry count of the trim input (0 — fail-closed empty), `b` =
  entry count of the collapse input (1 — retained whole), matching the
  cell's exact-entry asserts structurally.

  Probe source (inputs identical to the cell's, WsQualifiedAnnotationNameTest.java:978-1002):

  ```java
  package com.projectlightpath.analysis.java;
  import java.util.List;
  public class HeadroomProbe {
    public static void main(String[] args) {
      StringBuilder hugeSpaces = new StringBuilder("import a");
      for (int i = 0; i < 100_000; i++) hugeSpaces.append(' ');
      hugeSpaces.append("@;");
      StringBuilder spacedNoDot = new StringBuilder("import a");
      for (int i = 0; i < 100_000; i++) spacedNoDot.append(' ');
      spacedNoDot.append("z;");
      for (int round = 1; round <= 3; round++) {
        long t0 = System.nanoTime();
        List<String> a = SourceMetadataScannerTextLayer06.extractImportedNames(hugeSpaces.toString());
        long trim = System.nanoTime() - t0;
        long t1 = System.nanoTime();
        List<String> b = SourceMetadataScannerTextLayer06.extractImportedNames(spacedNoDot.toString());
        long collapse = System.nanoTime() - t1;
        System.out.printf("round %d: trimMs=%.2f collapseMs=%.2f sumMs=%.2f (bound=5000ms, sizes a=%d b=%d)%n",
            round, trim/1e6, collapse/1e6, (trim+collapse)/1e6, a.size(), b.size());
      }
    }
  }
  ```

- Full-suite deslop sweep (plan-review round 1): exactly 4 time-in-test
  findings exist in `src/test` today — the four dispositions; no
  unflagged clock sites remain ("every flagged site" coverage met).

## Residuals

- S2/S3/S4 keep their deslop findings: the tool cannot see by-design
  measurement; this is the AGENTS.md false-positive class. Any
  lane-level `--ignore time-in-test` decision is owner-gated and
  tracked with #488's policy track, not this slice.
- No production code changed.

## Gates

Recorded in the slice commits: `make adapter-test` (zero failures),
`make java-lint` (gate PASS, zero findings outside the reviewed
baseline), `make adapter-coverage` (85% floor met),
`deslop-please --lang java` (time-in-test 4 → 3, other kinds
unchanged).

## P-DESLOP-DELTA observed output (post-fix, 2027-01-01)

```
3 time-in-test
     17 error[field-leak];     13 error[long-file];      6 error[wide-directory];      4 error[tangle];      3 error[time-in-test];      1 error[module-cycle];
```

Full run preserved at 491-deslop-receipt.txt (session temp, outside the
tree). The remaining three time-in-test findings are S2/S3/S4, the
by-design measurement sites.
