#!/usr/bin/env python3
"""Enforce the business-logic unit-test coverage floor (issue #75).

Reads a JaCoCo XML report, applies the business-logic scoping rule recorded in
``config/coverage-floor.json`` (all ``src/main/java`` production sources minus
the reviewed exclusion list), computes scoped LINE coverage, and fails when it
drops below the floor. The floor is derived from a measured baseline — never an
aspirational number — and ratchets by editing the config in a reviewed change.

Fails closed on: missing/unparseable report, a report sourcefile that does not
map to a repo source (scope drift, e.g. test classes entering the report), an
exclusion whose executable-line count grew beyond its reviewed baseline, an
exclusion path that is neither in the report nor a repo file, a vacuous report
(zero scoped executable lines — an unattached agent cannot pass), and a
``floorPercent`` below the recorded ``minimumFloor``.
"""

from __future__ import annotations

import argparse
import json
import math
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


class CoverageFloorError(Exception):
    """A fail-closed condition of the coverage floor gate."""


def load_floor_config(path: Path) -> dict:
    try:
        raw = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        raise CoverageFloorError(f"cannot read coverage floor config {path}: {error}") from error
    if not isinstance(raw, dict) or raw.get("schemaVersion") != 1:
        raise CoverageFloorError("unsupported coverage floor schemaVersion")
    for key in ("metric", "floorPercent", "minimumFloor", "exclusions", "jacocoVersion"):
        if key not in raw:
            raise CoverageFloorError(f"coverage floor config missing field: {key}")
    if raw["metric"] != "line":
        raise CoverageFloorError(f"unsupported coverage metric: {raw['metric']}")
    floor = parse_percent(raw["floorPercent"], "floorPercent")
    minimum = parse_percent(raw["minimumFloor"], "minimumFloor")
    if floor < minimum:
        raise CoverageFloorError(
            f"floorPercent {floor} is below the recorded minimumFloor {minimum}; "
            "lowering the floor requires re-deriving the baseline in a reviewed change"
        )
    if not isinstance(raw["exclusions"], list):
        raise CoverageFloorError("exclusions must be a list")
    exclusions: dict[str, int] = {}
    for entry in raw["exclusions"]:
        if not isinstance(entry, dict):
            raise CoverageFloorError(f"exclusion entry must be an object: {entry}")
        for key in ("path", "executableLines", "rationale"):
            if key not in entry or not str(entry.get(key, "")).strip():
                raise CoverageFloorError(f"malformed exclusion entry (missing {key}): {entry}")
        # Strict integer: reject floats (72.9), booleans (true -> 1), and strings
        value = entry["executableLines"]
        if isinstance(value, bool) or not isinstance(value, int) or value < 0:
            raise CoverageFloorError(
                f"exclusion executableLines must be a non-negative integer: {entry}"
            )
        exclusions[entry["path"]] = value
    return {
        "floorPercent": floor,
        "minimumFloor": minimum,
        "exclusions": exclusions,
        "jacocoVersion": raw["jacocoVersion"],
    }


def parse_number(value, field: str) -> float:
    try:
        return float(value)
    except (TypeError, ValueError) as error:
        raise CoverageFloorError(f"coverage floor config field {field} must be numeric") from error


def parse_percent(value, field: str) -> float:
    number = parse_number(value, field)
    # NaN passes every comparison in the safe direction and would silently
    # disable both the minimum-floor guard and the floor itself.
    if not math.isfinite(number) or not 0.0 <= number <= 100.0:
        raise CoverageFloorError(
            f"coverage floor config field {field} must be a finite percentage in [0, 100]"
        )
    return number


def scoped_line_coverage(
    report: Path, repo_root: Path, exclusions: dict[str, int]
) -> dict[str, int]:
    try:
        root = ET.parse(report).getroot()
    except (OSError, ET.ParseError) as error:
        raise CoverageFloorError(f"cannot parse JaCoCo report {report}: {error}") from error
    covered = 0
    missed = 0
    seen: set[str] = set()
    for package in root.findall(".//package"):
        package_name = package.attrib.get("name", "").strip("/")
        for sourcefile in package.findall("sourcefile"):
            name = sourcefile.attrib.get("name", "")
            source_path = "/".join(part for part in ("src/main/java", package_name, name) if part)
            counter = sourcefile.find('counter[@type="LINE"]')
            file_missed = 0
            file_covered = 0
            if counter is None:
                # A sourcefile with executable code but no LINE counter
                # silently contributes 0/0 to the denominator (inflating
                # coverage). Fail closed when a sibling INSTRUCTION counter
                # shows the file has code (e.g., compiled without line
                # numbers). Marker interfaces with no counters at all stay 0/0.
                instruction = sourcefile.find('counter[@type="INSTRUCTION"]')
                if instruction is not None:
                    try:
                        im = int(instruction.attrib.get("missed", "0"))
                        ic = int(instruction.attrib.get("covered", "0"))
                        has_code = (im + ic) > 0
                    except ValueError:
                        has_code = True  # malformed sibling: fail closed
                    if has_code:
                        raise CoverageFloorError(
                            f"missing LINE counter for sourcefile with executable "
                            f"code: {source_path}")
            if counter is not None:
                # Both attributes must be present non-negative integers: a
                # counter with covered but no missed (or vice versa) silently
                # under-reports, and negative values corrupt the sums.
                raw_missed = counter.attrib.get("missed")
                raw_covered = counter.attrib.get("covered")
                if raw_missed is None or raw_covered is None:
                    raise CoverageFloorError(
                        f"incomplete LINE counter for {source_path}: "
                        f"missed={raw_missed!r} covered={raw_covered!r}"
                    )
                try:
                    file_missed = int(raw_missed)
                    file_covered = int(raw_covered)
                except ValueError as error:
                    raise CoverageFloorError(
                        f"malformed LINE counter in report for {source_path}: {error}"
                    ) from error
                if file_missed < 0 or file_covered < 0:
                    raise CoverageFloorError(
                        f"negative LINE counter for {source_path}: "
                        f"missed={file_missed} covered={file_covered}"
                    )
            seen.add(source_path)
            if source_path in exclusions:
                executable = file_missed + file_covered
                if executable > exclusions[source_path]:
                    raise CoverageFloorError(
                        f"exclusion grew: {source_path} now reports {executable} executable "
                        f"lines, reviewed baseline {exclusions[source_path]}; re-derive the "
                        "exclusion in a reviewed change"
                    )
                if not (repo_root / source_path).is_file():
                    raise CoverageFloorError(
                        f"exclusion is in the report but not a repo file (stale?): {source_path}"
                    )
                continue
            if not (repo_root / source_path).is_file():
                raise CoverageFloorError(
                    "report sourcefile does not map to a repo source (scope drift): "
                    + source_path
                )
            covered += file_covered
            missed += file_missed
    for path in exclusions:
        if path not in seen and not (repo_root / path).is_file():
            raise CoverageFloorError(
                f"exclusion path is neither in the report nor a repo file: {path}"
            )
    # Completeness (repo -> report): every production source must appear in the
    # report, otherwise its lines silently vanish from the denominator — the
    # exact silently-skipped-input defect class this gate exists to prevent.
    # Residual: rglob does not traverse symlinked directories under
    # src/main/java (none exist; the report->repo direction still follows
    # symlinks, so ghost entries fail closed).
    source_root = repo_root / "src" / "main" / "java"
    repo_sources = {
        "/".join(("src/main/java", *path.relative_to(source_root).parts))
        for path in source_root.rglob("*.java")
    } if source_root.is_dir() else set()
    missing = sorted(repo_sources - seen - set(exclusions))
    if missing:
        raise CoverageFloorError(
            "report is missing production sources (denominator incomplete): "
            + ", ".join(missing)
        )
    executable = covered + missed
    if executable == 0:
        raise CoverageFloorError(
            "scoped executable-line denominator is zero (unattached agent or wrong report)"
        )
    return {"covered": covered, "missed": missed, "executable": executable}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--floor-config", type=Path, required=True)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--repo-root", type=Path, default=Path("."))
    parser.add_argument(
        "--jacoco-version", default=None,
        help="JaCoCo version the lane actually used; must match the config")
    args = parser.parse_args()
    try:
        if not args.report.is_file():
            raise CoverageFloorError(f"missing JaCoCo report: {args.report}")
        config = load_floor_config(args.floor_config)
        if args.jacoco_version and args.jacoco_version != config["jacocoVersion"]:
            raise CoverageFloorError(
                f"lane JaCoCo version {args.jacoco_version} differs from the "
                f"reviewed config {config['jacocoVersion']}; regenerate the "
                "baseline or drop the JACOCO_VERSION override"
            )
        scoped = scoped_line_coverage(args.report, args.repo_root, config["exclusions"])
    except CoverageFloorError as error:
        print(f"coverage floor gate: {error}", file=sys.stderr)
        return 1
    percentage = scoped["covered"] * 100.0 / scoped["executable"]
    result = {
        "schemaVersion": 1,
        "metric": "line",
        "report": str(args.report),
        "covered": scoped["covered"],
        "missed": scoped["missed"],
        "executable": scoped["executable"],
        "percentage": round(percentage, 2),
        "percentageUnrounded": percentage,
        "floorPercent": config["floorPercent"],
        "minimumFloor": config["minimumFloor"],
        "exclusions": sorted(config["exclusions"]),
        "jacocoVersion": config["jacocoVersion"],
        "passed": percentage >= config["floorPercent"],
    }
    args.evidence.parent.mkdir(parents=True, exist_ok=True)
    args.evidence.write_text(json.dumps(result, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print(
        f"business-logic line coverage: {scoped['covered']}/{scoped['executable']} "
        f"({percentage:.4f}%), floor {config['floorPercent']}"
    )
    if percentage < config["floorPercent"]:
        print(
            f"coverage below required floor: {config['floorPercent']}", file=sys.stderr
        )
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
