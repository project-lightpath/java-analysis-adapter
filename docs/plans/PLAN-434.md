# PLAN-434 — the #367 split

#367 closed unmerged. Successors rebuild fresh off main (the #300-#303
precedent). The reference branch (t6-qualified-name-resolution) is a
content map only — cherry-pick content, never rebase.

## The cut

| PR | Scope | Issues landing | Depends on |
|----|-------|----------------|------------|
| S1 | ImportTree carrier + import-matcher migration + QNR ladder (S1a landed, PR #439) | #403 (S1a); #405 #406 #413 + the four #264 residuals (S1b) | — |
| S2 | Sealed/permits kind gates; supplier/binary consults | #383 #399 #400 #404 #407 #408 #414 #415 | S1 |
| S3 | Unicode-escape consult + sentinel + JavaSourceText transforms | #401 | S1 |
| S4 | Route/annotation surface, text layers (splits S4a/b/c at expansion) | #402 #416 | S2, S3 |
| S5 | tools/capture touches (~200 lines) | none | — |
| S6 | C-class regex migration: mirror compile-error check, ServiceLoader/Registration call-site scan, javac-mirror text helpers | owner-dispositioned 2026-12-25 | S1 (ImportTree conjuncts only) |

Each successor plan is written at plan-expansion from its issue
charters. The issue bodies carry the probe specs, fixtures, and fix
shapes — do not restate them in the plan.

## Regex ledger (2026-12-25, 144 sites)

1. A-class, 105 syntax-parsing sites: migrate per successor. S1: 22
   (landed). S2: 1. S3: 3. S4: 84 (splits at expansion).
2. B-class, 7 deliberately textual: quoted-string mask,
   CACHEABLE_PACKAGE charset gate, unicode-escape detector, RequestMethod
   tokens, Spring XML, version strings, binary $-prefix algebra.
3. C-class, 32 outside the split: the S6 successor. A-class does not
   wait on S6.

## Rules for every successor

1. Pin JAVA_HOME to Temurin 17.0.21.1+2 on every gate run.
2. Name in-memory parse units after the FILE — a 25+ JVM synthesizes a
   compact-unit wrapper named after the unit.
3. Lint baseline re-derivation: sorted-key canonical-JSON fingerprint
   (ORDER_MAP_ENTRIES_BY_KEYS + repo-root relativization).
4. Follow-up issues land in the owning PR — nothing is deferred.
5. Main (f33d3858) already contains the #381 merge (0b15126d); rebase
   natively.
