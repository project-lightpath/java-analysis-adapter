# PLAN-243-CR2 — The bot's round-2 production queue

STATUS: PLAN-CLOSED at round-5 confidence 93 (PLAN-SOUND,
CLOSE-IT — the loop's rounds 1-5 receipts in RESOLUTION-243).
Implementation phase: see §-ordering below (RED cells first:
the four §2 pins + K169-K171, then fixes 1-4 + the cap + the
threading; each mutation + gates per AGENTS).
## 5. Round-3 additions (the bot's third pass, folded per the triage)

1. **K149's private receipt** (4904627083): the cell's
   `privateField` declares no `private` modifier — the javadoc's
   private-included receipt claim is unpinned. FIXTURE FIX in
   the cell batch: `@Inject private Helper149 privateField;`
   with the package-private control retained.
2. **Producer-evidence nesting probe** (4904627079): the
   after-outer-declaration top-level `Factory` shape (no import
   reliance) gets a mandatory pin cell on the producer arm.
3. **Witness-arm anonymous parity** (4904627078): a mandatory
   pin cell that a REAL class named `unknown`'s members admit
   at their own positions while anonymous positions decline on
   the INHERITED path too (the defenses' scope gate should
   bite; the cell proves it).
4. **Canonical marker identity** (4904627074): EXTENDS Fix 1's
   spec — the direct-token check must be canonical-identity-
   verified (the memberTypeShadowsImport / canonicalAnnotation
   Occurrences seam's discipline, the same class as Fix 3): a
   same-simple-named foreign annotation (`@demo.Inject`) never
   admits through the new arms. Cell: the foreign-spelled
   injection on both arms declines; the canonical control
   admits.

CHAPTER CLOSE: rounds 1-5 closed the plan at 93; this section
completes the consolidation of all unresolved comment content.
Implementation = RED cells (every pin named in this document) →
fixes 1-4 + the §2 cap + the threading + §5's four items →
mutations → gates → the implementation review loop → push →
receipts to each thread inline.
