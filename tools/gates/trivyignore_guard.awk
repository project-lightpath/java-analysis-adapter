# RED_02 stub: the REVIEW_01 count check, extracted verbatim from the
# supply-chain-scan recipe so the matrix runner has a stable invocation
# target. Counts id: entries and expired_at: lines INDEPENDENTLY — the
# exact weakness CodeRabbit round 2 flagged (an expired_at: inside a
# statement block scalar inflates the count). Replaced by the allowlist
# guard in GREEN_02.
/^([[:space:]]*-[[:space:]]*id:)/ { ids++ }
/^[[:space:]]*expired_at:/ { exps++ }
END {
  if (ids != exps) {
    printf "triage guard: %d entries, %d expiries\n", ids, exps > "/dev/stderr"
    exit 1
  }
}
