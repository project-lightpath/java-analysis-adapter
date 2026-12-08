#!/usr/bin/env bash
# Matrix runner for the .trivyignore.yaml triage guard (#199 RED_02/GREEN_02).
# Encodes the probe matrix from docs/plans/PLAN-190-native-gates-round2.md
# (v7): every cell is a fixture file plus an expected pass/fail. The guard
# under test is tools/gates/trivyignore_guard.awk. Bash only — no Python
# (owner direction, #190 native-gates).
set -u
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
GUARD="$ROOT/tools/gates/trivyignore_guard.awk"
TMP="$(mktemp -d "${TMPDIR:-/tmp}/trivyignore-guard.XXXXXX")"
trap 'rm -rf "$TMP"' EXIT
pass=0
fail=0

cell() { # cell <name> <expect: pass|fail>
  local name="$1" expect="$2" result
  if [ ! -f "$TMP/$1.yaml" ]; then
    echo "trivyignore-guard-test: missing fixture [$1]" >&2
    fail=$((fail + 1))
    return
  fi
  if LC_ALL=C awk -f "$GUARD" "$TMP/$1.yaml" >/dev/null 2>&1; then result=pass; else result=fail; fi
  if [ "$result" = "$expect" ]; then
    pass=$((pass + 1))
  else
    fail=$((fail + 1))
    echo "trivyignore-guard-test: FAIL [$name]: expected $expect, got $result" >&2
  fi
}

# ---- cell 1: empty / [] / comment-only ----
: > "$TMP/c01a.yaml"
printf 'vulnerabilities: []\n' > "$TMP/c01b.yaml"
printf '# nothing triaged\n\n# another comment\n' > "$TMP/c01c.yaml"

# ---- cell 2: valid entry ----
cat > "$TMP/c02.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-2026-1
    expired_at: 2027-06-30
    statement: remediated upstream; waiting for release
EOF

# ---- cell 3: real expiry + decoy expired_at inside statement block ----
cat > "$TMP/c03.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-2026-1
    expired_at: 2027-06-30
    statement: |
      rationale text
      expired_at: 2099-01-01
EOF

# ---- cell 4: decoy expiry in another entry's statement; second entry bare ----
cat > "$TMP/c04.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-2026-1
    expired_at: 2027-06-30
    statement: |
      rationale
      expired_at: 2099-01-01
  - id: CVE-2026-2
    statement: awaiting a fix
EOF

# ---- cell 5: entry with no expired_at ----
cat > "$TMP/c05.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-2026-1
    statement: no expiry here
EOF

# ---- cell 6: inline flow ----
printf 'vulnerabilities: [{id: CVE-1, statement: x}]\n' > "$TMP/c06.yaml"

# ---- cell 7: multi-line flow ----
cat > "$TMP/c07.yaml" <<'EOF'
vulnerabilities: [{
  id: CVE-1,
  statement: x
}]
EOF

# ---- cell 8: non-canonical entry starts ----
cat > "$TMP/c08a.yaml" <<'EOF'
vulnerabilities:
  -  id: CVE-1
    expired_at: 2027-06-30
EOF
cat > "$TMP/c08b.yaml" <<'EOF'
vulnerabilities:
  - id : CVE-1
    expired_at: 2027-06-30
EOF
cat > "$TMP/c08c.yaml" <<'EOF'
vulnerabilities:
  - &e
    id: CVE-1
    expired_at: 2027-06-30
EOF

# ---- cell 9: decoy - id: inside a block scalar (different indent) ----
cat > "$TMP/c09.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: |
      rationale:
      - id: decoy line
EOF

# ---- cell 10: decoy - id: at dash indent inside a quoted scalar ----
cat > "$TMP/c10.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: "text
      - id: decoy"
EOF

# ---- cell 11: smuggled expired_at at key indent inside quoted scalar ----
cat > "$TMP/c11.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    statement: "reviewed, see
    expired_at: 2030-01-01
      rest of the rationale"
EOF

# ---- cell 12: quoted expired_at ----
cat > "$TMP/c12.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: "2027-06-30"
    statement: x
EOF

# ---- cell 12b: mid-value apostrophe and pipe chars are inert ----
cat > "$TMP/c12b1.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: owner's call, doesn't fail
EOF
cat > "$TMP/c12b2.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: a | b > c
EOF

# ---- cell 12c: unclosed leading quote ----
cat > "$TMP/c12c.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: 'unclosed
EOF

# ---- cell 12d: trailing comments ----
cat > "$TMP/c12d.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1 # see advisory
    expired_at: 2027-06-30 # near-term
    statement: | # rationale
      text
EOF

# ---- cell 12e: digit block indicator ----
cat > "$TMP/c12e.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: |2
      text
EOF

# ---- cell 12f: folded scalar ----
cat > "$TMP/c12f.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: >
      text
EOF

# ---- cell 12g: empty statement + deferred opening quote ----
cat > "$TMP/c12g.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    statement:
    "open scalar continues
    expired_at: 2027-01-01
    and closes here"
EOF

# ---- cell 12h: paths item opening a deferred quote ----
cat > "$TMP/c12h.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    paths:
      - "open
    expired_at: 2099-01-01
EOF

# ---- cell 12i: empty key value alone ----
cat > "$TMP/c12i.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: #124 is a false positive
EOF

# ---- cell 12j: zero space after colon ----
cat > "$TMP/c12j.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at:2030-01-01
    statement: x
EOF

# ---- cell 12k: block-scalar content beginning with a quote ----
cat > "$TMP/c12k.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: |
      "quoted-looking" text
EOF

# ---- cell 12l: deeper line after header, before any entry ----
cat > "$TMP/c12l.yaml" <<'EOF'
vulnerabilities:
    just a string
  - id: CVE-1
    expired_at: 2027-06-30
EOF

# ---- cell 12m: paths: opening quote swallowing a key-indent decoy ----
cat > "$TMP/c12m.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    paths: "
    expired_at: 2027-01-01
    "
EOF

# ---- cell 13: expired_at as a block scalar ----
cat > "$TMP/c13.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: |
      2027-06-30
    statement: x
EOF

# ---- cell 14: other section keys / second header / [] then entries ----
cat > "$TMP/c14a.yaml" <<'EOF'
misconfig:
  - id: CVE-1
EOF
cat > "$TMP/c14b.yaml" <<'EOF'
vulnerabilities: []
  - id: CVE-1
    expired_at: 2027-06-30
EOF
cat > "$TMP/c14c.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
vulnerabilities:
  - id: CVE-2
    expired_at: 2027-06-30
EOF

# ---- cell 15: entries with no header ----
cat > "$TMP/c15.yaml" <<'EOF'
- id: CVE-1
  expired_at: 2027-06-30
EOF

# ---- cell 16: duplicate expired_at keys (presence-only) ----
cat > "$TMP/c16.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    expired_at: 2028-01-01
    statement: x
EOF

# ---- cell 17: CRLF line endings ----
printf 'vulnerabilities:\r\n  - id: CVE-1\r\n    expired_at: 2027-06-30\r\n    statement: x\r\n' > "$TMP/c17.yaml"

# ---- cell 18: UTF-8 BOM ----
printf '\xef\xbb\xbf# comment\nvulnerabilities:\n  - id: CVE-1\n    expired_at: 2027-06-30\n    statement: x\n' > "$TMP/c18.yaml"

# ---- cell 19: near-miss key tokens ----
cat > "$TMP/c19a.yaml" <<'EOF'
vulnerabilities:
  - ids: CVE-1
    expired_at: 2027-06-30
EOF
cat > "$TMP/c19b.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at : 2027-06-30
    statement: x
EOF

# ---- cell 20: sequence-item indentation ----
cat > "$TMP/c20a.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    paths:
      - com/example/Class.java
EOF
cat > "$TMP/c20b.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    paths:
    - com/example/Class.java
EOF

# ---- cell 21: expired_at at top-level indent ----
cat > "$TMP/c21.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    statement: x
expired_at: 2027-06-30
EOF

# ---- cell 22: unicode statement, URL with colons in a block ----
cat > "$TMP/c22.yaml" <<'EOF'
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
    statement: |
      rationale — see https://example.com/advisory?a=1&b=2 for details
EOF

# ---- cell 14c2: second header BEFORE entries ----
cat > "$TMP/c14c2.yaml" <<'EOF'
vulnerabilities:
vulnerabilities:
  - id: CVE-1
    expired_at: 2027-06-30
EOF

cell c01a pass;  cell c01b pass;  cell c01c pass
cell c02 pass;   cell c03 pass
cell c04 fail;   cell c05 fail;  cell c06 fail;  cell c07 fail
cell c08a fail;  cell c08b fail; cell c08c fail
cell c09 fail;   cell c10 fail;  cell c11 fail
cell c12 fail
cell c12b1 pass; cell c12b2 pass
cell c12c fail;  cell c12d pass; cell c12e fail; cell c12f fail
cell c12g fail;  cell c12h fail; cell c12i fail; cell c12j fail
cell c12k fail;  cell c12l fail; cell c12m fail
cell c13 fail;   cell c14a fail; cell c14b fail; cell c14c fail; cell c14c2 fail
cell c15 fail;   cell c16 pass
cell c17 pass;   cell c18 pass
cell c19a fail;  cell c19b fail
cell c20a pass;  cell c20b fail
cell c21 fail;   cell c22 pass

echo "trivyignore-guard-test: $pass passed, $fail failed (of $((pass + fail)))"
[ "$fail" -eq 0 ]
