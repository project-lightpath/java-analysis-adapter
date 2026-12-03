#!/usr/bin/env python3
"""Validate the supply-chain triage file (.trivyignore.yaml) for issue #74.

The triage contract: every suppressed vulnerability entry must carry Trivy's
native schema fields — ``id``, ``expired_at`` (a future date), and a
``statement`` rationale — so the allow-list cannot silently rot. Trivy 0.72.0
itself honors ``expired_at`` (probe-verified with a live vulnerable
dependency); this validator provides defense-in-depth: schema completeness,
stale-entry visibility, and clean diagnostics.

An absent file passes (validity, not existence, is the contract — the scan
gate itself is the forcing function for what needs triage).
"""

from __future__ import annotations

import argparse
import datetime as dt
import re
import sys
from pathlib import Path

try:
    import yaml
    _PYYAML_AVAILABLE = True
except ImportError:  # pragma: no cover - exercised only on hosts without PyYAML
    _PYYAML_AVAILABLE = False


class TriageError(Exception):
    """A fail-closed condition of the triage validator."""


def validate_ignorefile(path: Path, today: dt.date | None = None) -> list[str]:
    """Returns a list of violation messages; empty means valid."""
    if not path.is_file():
        return []
    if not _PYYAML_AVAILABLE:
        # A trivially empty triage file (no entries to validate) passes
        # without PyYAML; only a file with actual content requires it.
        try:
            text = path.read_text(encoding="utf-8").strip()
            # Strip comment lines and check if what remains is just an empty
            # vulnerabilities list (or nothing at all)
            content_lines = [
                line for line in text.splitlines()
                if line.strip() and not line.strip().startswith("#")
            ]
            non_vuln = [
                line for line in content_lines
                if "vulnerabilities" not in line and line.strip() not in ("[]", "")
            ]
            if not non_vuln:
                return []  # trivially empty: no entries, no PyYAML needed
        except OSError:
            pass  # fall through to the PyYAML requirement
        return [
            f"PyYAML is required to parse the triage file {path} "
            "(python3 -m pip install pyyaml)"
        ]

    class UniqueKeyLoader(yaml.SafeLoader):
        """SafeLoader that rejects duplicate mapping keys instead of silently
        keeping only the last occurrence."""

    def no_duplicates(loader, node, deep=False):
        mapping = {}
        for key_node, value_node in node.value:
            key = loader.construct_object(key_node, deep=deep)
            try:
                if key in mapping:
                    raise yaml.constructor.ConstructorError(
                        None, None, f"duplicate key {key!r} in triage file", key_node.start_mark)
                mapping[key] = loader.construct_object(value_node, deep=deep)
            except TypeError as error:
                raise yaml.constructor.ConstructorError(
                    None, None, f"unhashable or invalid key {key!r} in triage file",
                    key_node.start_mark) from error
        return mapping

    UniqueKeyLoader.add_constructor(
        yaml.resolver.BaseResolver.DEFAULT_MAPPING_TAG, no_duplicates)
    try:
        raw = yaml.load(path.read_text(encoding="utf-8"), Loader=UniqueKeyLoader)
    except (OSError, yaml.YAMLError) as error:
        return [f"unparsable triage file {path}: {error}"]
    if raw is None:
        return []
    if not isinstance(raw, dict):
        return [f"triage file must be a mapping, was {type(raw).__name__}"]
    non_string_top_level = sorted(
        repr(key) for key in raw if not isinstance(key, str))
    if non_string_top_level:
        return [f"non-string top-level keys {non_string_top_level}; keys must be strings"]
    extra_top_level = sorted(set(raw) - {"vulnerabilities"})
    if extra_top_level:
        return [f"unexpected top-level keys: {extra_top_level}; expected only 'vulnerabilities'"]
    entries = raw.get("vulnerabilities")
    if entries is None:
        return ["missing 'vulnerabilities'"]
    if not isinstance(entries, list):
        return ["'vulnerabilities' must be a list"]
    today = today or dt.datetime.now(dt.timezone.utc).date()
    violations: list[str] = []
    for index, entry in enumerate(entries):
        if not isinstance(entry, dict):
            violations.append(f"entry {index} must be a mapping")
            continue
        entry_id = entry.get("id")
        if not isinstance(entry_id, str) or not entry_id.strip():
            violations.append(f"entry {index}: missing non-empty 'id'")
            entry_id = f"entry {index}"
        statement = entry.get("statement")
        if not isinstance(statement, str) or not statement.strip():
            violations.append(f"{entry_id}: missing non-empty 'statement' rationale")
        expired_at = entry.get("expired_at")
        parsed = None
        if isinstance(expired_at, dt.datetime):
            violations.append(f"{entry_id}: 'expired_at' must be an ISO date (yyyy-mm-dd)")
        elif isinstance(expired_at, dt.date):
            # PyYAML parses date scalars natively — the correct form.
            parsed = expired_at
        elif isinstance(expired_at, str) and re.fullmatch(r"\d{4}-\d{2}-\d{2}", expired_at):
            # A QUOTED date-only string parses here but Trivy 0.72.0 decodes
            # expired_at into time.Time (yaml.v3): the quoted value reaches
            # Time.UnmarshalText, which requires RFC3339 and rejects it, so
            # both scans would fail after validation reported success.
            violations.append(
                f"{entry_id}: 'expired_at' must be an UNQUOTED YAML date "
                "(yyyy-mm-dd), not a quoted string")
        elif expired_at in (None, ""):
            violations.append(f"{entry_id}: missing 'expired_at'")
        else:
            # Basic-format dates and other scalars Trivy's RFC3339 parse rejects.
            violations.append(f"{entry_id}: 'expired_at' must be an ISO date (yyyy-mm-dd)")
        if parsed is not None:
            # Trivy 0.72.0 itself honors expired_at (probe-verified with a
            # live vulnerable dependency: an entry dated 2020-01-01 did NOT
            # suppress its CVE). It prunes the entry at UTC midnight of
            # expired_at, so an expiry of today is already stale for the
            # scan; this validator is defense-in-depth for schema
            # completeness and visibility.
            if parsed <= today:
                violations.append(
                    f"{entry_id}: triage expired {parsed} (re-triage or remove the entry)"
                )
        non_string_entry_keys = sorted(
            repr(key) for key in entry if not isinstance(key, str))
        if non_string_entry_keys:
            violations.append(
                f"{entry_id}: non-string keys {non_string_entry_keys}")
        unknown = sorted(
            key for key in set(entry) - {"id", "expired_at", "statement", "paths", "purls"}
            if isinstance(key, str))
        if unknown:
            violations.append(f"{entry_id}: unknown fields {unknown}")
    return violations


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ignorefile", type=Path, required=True)
    args = parser.parse_args()
    violations = validate_ignorefile(args.ignorefile)
    for violation in violations:
        print(f"triage file violation: {violation}", file=sys.stderr)
    if violations:
        return 1
    print("triage file: valid (or absent)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
