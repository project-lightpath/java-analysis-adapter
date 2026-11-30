# Adapter demo — attestation-driven reachability

A self-contained, runnable demo of the java-analysis-adapter: analyze a
small Spring Boot fixture repository and answer, for a signed public
symbol, "is it reachable from an entrypoint — and with what certainty?"

## Run it

```bash
./demo/run-demo.sh
```

Requires a JDK 17+ (`javac`/`java` on PATH). The script builds the
adapter, compiles the fixture, runs the full analysis, and prints the
reachability answer.

## What you see

Two artifacts land in `demo/out/` (gitignored):

- **`facts.json`** — the adapter's fact sets: provider facts (call
  edges with certainty) and framework facts (routes, dependency
  injection, Spring Data delegation, proxies, lifecycle callbacks).
- **`reachability.json`** — the attestation-driven answer. The demo
  manifest (`attestation-manifest.json`) names two symbols:

  1. `org.springframework.data.jpa.repository.support.SimpleJpaRepository#save`
     — a dependency public symbol (the CVE-shaped question: "if this
     library method is affected, what production code reaches it?").
     The answer is the reverse chain with **per-edge certainty**:

     ```
     SimpleJpaRepository#save
       <- (definite, delegated_implementation)  AccountRepository#save
       <- (possible, declared_invokes)          AccountService#create
       <- (definite, invokes)                   AccountController#create
       <- (possible, framework_entrypoint)      external HTTP GET /accounts
     ```

     plus the honest abstentions: two `no_entrypoint_reached` branches
     (the `OtherService` fan-in that no route reaches, and the
     generated Spring Data proxy branch) — the adapter reports them as
     unterminated instead of fabricating a chain.

  2. `demo.AccountController#create` — an application entry point; the
     answer is its route root (`external HTTP GET /accounts`).

## The pieces

| File | What it is |
| --- | --- |
| `fixture/src/main/java/demo/` | the analyzed "application": controller → service → repository, plus a service no route reaches |
| `fixture/src/main/java/org/springframework/` | minimal compile-time stubs of the Spring APIs the fixture imports (the adapter does not need the real jars) |
| `context.template.json` | the VPE handoff context (paths are rendered by the script) |
| `attestation-manifest.json` | the ADR-0057-shaped signed-symbol manifest |
| `run-demo.sh` | build + compile + analyze + print |

## Certainty, briefly

Every edge carries `definite` / `possible` / `unresolved`. A chain's
`allEdgesDefinite` distinguishes a proven path from one containing
possible edges — different answers, never collapsed. When a symbol
matches nothing (or ambiguously), the join abstains; it never
fabricates a chain.
