#!/usr/bin/env python3
"""Enforce that a surefire lane actually ran its expected tests (issue #164).

Reads every ``TEST-*.xml`` in a surefire report directory, sums the
``tests``/``failures``/``errors``/``skipped`` attributes across files, and
fails unless the totals are EXACTLY the expected test count with zero
failures, errors, and skips. Exact (not ``>=``) by design: a dropped or
silently skipped test must fail the lane loudly, never pass it — the
"incomplete scans must be visible" rule.

Fails closed on: an absent report directory (the lane's execution was skipped
or miswired), a directory with no ``TEST-*.xml`` files, malformed or
non-numeric count attributes, and any nonzero failure/error/skip total.
Non-``TEST-*.xml`` files in the directory are ignored (surefire writes other
bookkeeping files there).
"""

from __future__ import annotations

import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


class SurefireLaneError(Exception):
    """A fail-closed condition of the surefire lane guard."""


def parse_counts(report: Path) -> dict[str, int]:
    """Sums the testsuite count attributes across the lane's TEST-*.xml files."""
    if not report.is_dir():
        raise SurefireLaneError(
            f"surefire report directory is absent: {report} — the lane's "
            "execution did not run (skipped, miswired, or the reports were "
            "cleaned and never regenerated)"
        )
    # The glob's own boundary: fnmatch's '*' matches the EMPTY string, so a
    # file named exactly TEST-.xml (empty stem) would match "TEST-*.xml" and
    # poison the totals — the length guard excludes it (probe-verified by the
    # decoy matrix cell).
    files = sorted(
        path
        for path in report.glob("TEST-*.xml")
        if path.is_file() and len(path.name) > len("TEST-.xml")
    )
    if not files:
        raise SurefireLaneError(
            f"no TEST-*.xml reports in {report} — the lane ran zero tests"
        )
    totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    for path in files:
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError as error:
            raise SurefireLaneError(f"cannot parse surefire report {path}: {error}") from error
        if root.tag != "testsuite":
            raise SurefireLaneError(
                f"unexpected root element <{root.tag}> in {path}: expected <testsuite>"
            )
        for attribute in totals:
            raw = root.get(attribute)
            if raw is None or not re.fullmatch(r"[0-9]+", raw or ""):
                raise SurefireLaneError(
                    f"{path} has a missing or non-numeric {attribute!r} "
                    f"attribute: {raw!r}"
                )
            totals[attribute] += int(raw)
    return totals


def check_lane(report: Path, expected_tests: int) -> dict[str, int]:
    if expected_tests < 0:
        raise SurefireLaneError(f"--expected-tests must be non-negative: {expected_tests}")
    if expected_tests == 0:
        # A zero-test lane is never a legitimate pass: without this guard the
        # CLI contract would let `--expected-tests 0` claim success on an
        # empty (but well-formed) report.
        raise SurefireLaneError(
            "--expected-tests must be at least 1: a zero-test lane is a "
            "silently skipped lane, not a green one"
        )
    totals = parse_counts(report)
    if totals["failures"] or totals["errors"]:
        raise SurefireLaneError(
            f"lane reported failures={totals['failures']} errors={totals['errors']}"
        )
    if totals["skipped"]:
        raise SurefireLaneError(
            f"lane skipped {totals['skipped']} test(s): a skipped test is a "
            "silent lane reduction"
        )
    if totals["tests"] != expected_tests:
        raise SurefireLaneError(
            f"lane ran {totals['tests']} test(s), expected exactly {expected_tests}: "
            "bump --expected-tests in the Makefile recipe in the same change "
            "that added or removed a @Test (never weaken the guard to a >= bound)"
        )
    return totals


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--reports", required=True, type=Path,
                        help="surefire report directory for the lane")
    parser.add_argument("--expected-tests", required=True, type=int,
                        help="exact number of tests the lane must run")
    arguments = parser.parse_args()
    try:
        totals = check_lane(arguments.reports, arguments.expected_tests)
    except SurefireLaneError as error:
        print(f"check_surefire_lane: FAIL: {error}", file=sys.stderr)
        return 1
    print(
        "check_surefire_lane: OK: "
        f"tests={totals['tests']} failures={totals['failures']} "
        f"errors={totals['errors']} skipped={totals['skipped']}"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
