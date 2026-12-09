# Triage-file guard (#190 native-gates round 2, GREEN_02): every
# .trivyignore.yaml entry must carry an UNQUOTED yyyy-mm-dd expired_at at
# its entry key indent — Trivy 0.72 honors an expiry only when present, and
# an entry without one suppresses indefinitely.
#
# Strict line-grammar allowlist per docs/plans/PLAN-190-native-gates-round2.md
# (v7). The guard does not try to detect entries; it rejects every line it
# cannot attribute (fail-closed). Rule precedence: header, entry-start shape
# (any indent), entry keys, continuation, catch-all. Bash/awk only — no
# Python (owner direction). Tested by tools/gates/test_trivyignore_guard.sh.
# Invoke with LC_ALL=C: the BOM strip and the quote/[^ ] checks are
# byte-based, and gawk in a UTF-8 locale is character-based without it.
function fail(msg) {
  printf "triage guard: %s (line %d)\n", msg, NR > "/dev/stderr"
  bad = 1
  exit 1
}
BEGIN { header_seen = 0; terminal = 0; entries_open = 0; dash_indent = -1; key_indent = -1; has_exp = 0; bad = 0 }
NR == 1 { if (substr($0, 1, 3) == "\357\273\277") $0 = substr($0, 4) }  # UTF-8 BOM
{ sub(/\r$/, "") }                                                      # CRLF
/^[[:space:]]*$/ { next }                                               # blank
/^[[:space:]]*#/ { next }                                               # full-line comment
{
  line = $0
  match(line, /^[ ]*/)
  ind = RLENGTH
  # ---- rule 1: header ----
  if (entries_open == 0 && ind == 0 && line ~ /^vulnerabilities:[ ]*(\[\][ ]*)?$/) {
    if (header_seen) fail("second vulnerabilities: header")
    header_seen = 1
    if (line ~ /\[\]/) terminal = 1
    next
  }
  if (terminal) fail("content after vulnerabilities: []")
  if (header_seen == 0) fail("content before the vulnerabilities: header")
  # ---- rule 2: entry-start shape, evaluated at ANY indent (before rule 4) ----
  if (line ~ /^[ ]*-[ ]*id[ ]*:/) {
    if (line !~ /^[ ]*- id:[ ]+[^ ].*$/) fail("non-canonical entry start")
    if (dash_indent < 0) { dash_indent = ind; key_indent = ind + 2 }
    if (ind != dash_indent) fail("entry start at a different indent")
    val = line
    sub(/^[ ]*- id:[ ]+/, "", val)
    if (val ~ /^#/) val = ""
    if (val ~ /^["']/) fail("entry id value begins with a quote")
    sub(/[[:space:]]#.*$/, "", val)
    if (val == "") fail("empty id value")
    if (entries_open && !has_exp) fail("entry without expired_at")
    entries_open = 1
    has_exp = 0
    next
  }
  if (entries_open == 0) fail("content before the first entry")
  # ---- rule 3: entry keys at exactly the key indent ----
  rest = substr(line, ind + 1)
  if (ind == key_indent && rest ~ /^(id|expired_at|statement|paths|purls):/) {
    if (rest !~ /^(id|expired_at|statement|paths|purls):([ ]|$)/)
      fail("space required after the colon")
    key = rest
    sub(/:.*/, "", key)
    val = rest
    sub(/^[a-z_]+:/, "", val)
    sub(/^[ ]+/, "", val)
    if (val ~ /^#/) val = ""
    if (val ~ /^["']/) fail("key value begins with a quote")
    sub(/[[:space:]]#.*$/, "", val)
    if (val ~ /^[|>]/ && val !~ /^\|[+-]?[ ]*$/) fail("non-canonical block indicator")
    if (key == "id" || key == "expired_at" || key == "statement") {
      if (val == "") fail("empty value for " key)
    }
    if (key == "expired_at") {
      if (val !~ /^[0-9]{4}-[0-9]{2}-[0-9]{2}[ ]*$/) fail("expired_at must be an unquoted yyyy-mm-dd date")
      has_exp = 1
    }
    next
  }
  # ---- rule 4: continuation (strictly deeper) ----
  if (ind > key_indent) {
    c = line
    sub(/^[ ]*/, "", c)
    sub(/^-[[:space:]]*/, "", c)
    if (c ~ /^["']/) fail("quoted scalar opened on a continuation line")
    next
  }
  # ---- catch-all ----
  fail("non-canonical line")
}
END {
  if (!bad && entries_open && !has_exp) {
    print "triage guard: entry without expired_at" > "/dev/stderr"
    exit 1
  }
}
