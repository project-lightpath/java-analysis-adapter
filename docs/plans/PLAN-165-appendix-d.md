# PLAN-165 appendix D — the classic arm's String shadow space (exhaustive)

From the orchestration parent's independent adversarial loop on the
round-7 threads (5 rounds, 6 MAJORs, javac-probed;
`origin/issue-94-registration-models:docs/plans/PLAN-177-round7-shadow-scope.md`),
verified against e6945e8 (every cell probed end-to-end under the pinned
Temurin 25.0.5.1+2, plus javac adjudication for the type-parameter
shapes) and closed red-first.

## Verification (against e6945e8)

| Cell | Verification | Disposition |
|---|---|---|
| 1. CU-top-level String (regular file, no import) | No fact emitted — the scoped check treats a unit top-level type as in scope throughout | Handled; PINNED by j26 |
| 2. Interface-inherited member (`implements`) | Fact emitted — the chain check missed inherited members | FIXED; j22 |
| 3. Method type parameter `<String>` | Fact emitted; javac-verified: the shape COMPILES and `java demo.App` rejects it ("Main method not found" — the parameter erases to `Object[]`), the cleanest fabrication proof | FIXED; j23 |
| 3b. Class type parameter | javac REJECTS the shape ("non-static type variable String cannot be referenced from a static context") — excluded by compile rule, confirming the parent's reviewers | Residual: the textual arm's illegal-input over-emission class |
| 4. Cross-file selected-file superclass member | Fact emitted | FIXED; j24 |
| 5. Single-static-import of a type named String | Fact emitted (`extractImportedNames` cannot see static imports) | FIXED; j25 (decline) + the on-demand complement (emit) |
| 6. Sibling-nested mutant (`App.Inner.String` at `App.main`) | Correct EMIT (not in scope) | Handled; PINNED by j27 |

## Design

`resolvesToJavaLangString` gains three arms before the existing
shadow/import logic:

1. **Method type parameter** (cell 3): a masked-header scan for
   `<\s*String\b` over the declaration header (comments stripped via the
   structural source, annotation arguments masked — the parent's route;
   no METHOD-regex capture group added). For a classic main's header the
   only `<` is the type-parameter section (the return type is void).
2. **Single-static-import** (cell 5): `import\s+static\s+[\w.]+\.String\s*;`
   matched on the file source — the single-static spelling naming String
   as the last segment imports a shadowing type (javac-probed); the
   on-demand spelling never shadows and is deliberately not matched. A
   single-static import of a static FIELD named String also matches —
   the textual detection cannot distinguish, a recorded safe
   over-approximation.
3. **Inherited members** (cells 2 and 4): the existing TextLayer21
   lexical machinery — `inheritedMemberTypeCandidates(owner, "String",
   file)` for each enclosing chain type (rendered names, outermost
   first). The machinery resolves extends AND implements clauses
   (`parentSpellings` covers both), cross-file, multi-level through the
   frontier walk, with accessibility checks (`isAccessibleMemberType`) —
   richer than the parent's single-level route and the established
   codebase pattern.

## Cells

j22 (interface member), j23 (method type parameter), j24 (cross-file
superclass), j25 (single-static-import decline + on-demand complement
emit), j26 (CU-top-level pin), j27 (sibling-nested mutant pin). All six
verified RED against e6945e8 where fabricating (j22-j25), and the pins
(j26/j27) verified passing (the handled cells).

## Residuals

- Class type parameters: excluded by compile rule (javac rejects the
  static-context reference); the textual arm's illegal-input
  over-emission class.
- Same-package String shadowing (no import): the annotation lookalike
  discipline's residual class.
- A single-static-import of a static FIELD named String also declines
  (type/field indistinguishable textually) — the safe direction.
