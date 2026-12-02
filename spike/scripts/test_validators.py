#!/usr/bin/env python3
"""Synthetic regression tests for the contract and changed-coverage validators."""

from __future__ import annotations

import importlib.util
import json
import os
import re
import stat
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch


ROOT = Path(__file__).parent


def load_module(name: str, filename: str):
    spec = importlib.util.spec_from_file_location(name, ROOT / filename)
    if spec is None or spec.loader is None:
        raise AssertionError(f"cannot load validator module: {filename}")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


COVERAGE = load_module("validate_changed_coverage", "validate_changed_coverage.py")
CONTRACT = load_module("validate_contract_fixtures", "validate_contract_fixtures.py")


class ChangedCoverageValidatorTest(unittest.TestCase):
    """Covers revision binding and missing JaCoCo entries."""

    def test_sidecar_must_match_requested_revisions(self):
        with tempfile.TemporaryDirectory() as directory:
            evidence = Path(directory) / "evidence.json"
            sidecar = evidence.parent / "changed-lines.json"
            sidecar.write_text(json.dumps({
                "base": "wrong-base",
                "head": "head",
                "files": {"src/Main.java": [4]},
            }), encoding="utf-8")
            with patch.object(
                COVERAGE,
                "git_changed_lines",
                side_effect=subprocess.CalledProcessError(1, "git"),
            ):
                with self.assertRaisesRegex(RuntimeError, "revisions do not match"):
                    COVERAGE.changed_lines(Path(directory), "base", "head", ".java", evidence)

    def test_missing_jacoco_file_is_reported_and_can_be_allowlisted(self):
        with tempfile.TemporaryDirectory() as directory:
            report = Path(directory) / "jacoco.xml"
            evidence = Path(directory) / "coverage.json"
            report.write_text("report", encoding="utf-8")
            changed = {
                "src/main/java/demo/Missing.java": {10},
                "src/main/java/demo/Present.java": {11},
                "src/test/java/demo/MainTest.java": {12},
            }
            executable = {"src/main/java/demo/Present.java": {11}}
            covered = {"src/main/java/demo/Present.java": {11}}
            argv = [
                "validate_changed_coverage.py",
                "--base", "base",
                "--head", "head",
                "--report", str(report),
                "--evidence", str(evidence),
            ]
            with patch.object(COVERAGE, "git_changed_lines", return_value=changed), \
                    patch.object(COVERAGE, "jacoco_lines", return_value=(executable, covered)), \
                    patch.object(sys, "argv", argv):
                self.assertEqual(1, COVERAGE.main())
            result = json.loads(evidence.read_text(encoding="utf-8"))
            self.assertEqual(["src/main/java/demo/Missing.java"], result["missingFiles"])

            allowlisted = Path(directory) / "allowlisted.json"
            argv.append("--allow-missing")
            argv.append("src/main/java/demo/Missing.java")
            argv[argv.index("--evidence") + 1] = str(allowlisted)
            with patch.object(COVERAGE, "git_changed_lines", return_value=changed), \
                    patch.object(COVERAGE, "jacoco_lines", return_value=(executable, covered)), \
                    patch.object(sys, "argv", argv):
                self.assertEqual(0, COVERAGE.main())


class ContractFixtureValidatorTest(unittest.TestCase):
    """Covers tracked symlink types and manifest ownership of the VPE fixture."""

    @staticmethod
    def mode(path: Path) -> str:
        actual = path.lstat().st_mode
        if stat.S_ISLNK(actual):
            return "120000"
        return "100755" if stat.S_IMODE(actual) & stat.S_IXUSR else "100644"

    def run_validator(self, java_root: Path, vpe_root: Path, manifest: Path, evidence: Path):
        argv = [
            "validate_contract_fixtures.py",
            "--java-root", str(java_root),
            "--vpe-root", str(vpe_root),
            "--vpe-sha", "vpe-commit",
            "--vpe-tree-manifest", str(manifest),
            "--evidence-root", str(evidence),
        ]
        with patch.object(sys, "argv", argv):
            return CONTRACT.main()

    def fixture_roots(self):
        directory = tempfile.TemporaryDirectory()
        root = Path(directory.name)
        java_root = root / "java"
        vpe_root = root / "vpe"
        fixture = "spike/contracts/dependency-coordinate-manifest.json"
        vpe_fixture = "analysiscontext/testdata/dependency-coordinate-manifest.json"
        (java_root / fixture).parent.mkdir(parents=True)
        (vpe_root / vpe_fixture).parent.mkdir(parents=True)
        content = b'{"schemaVersion":"0.1.0"}\n'
        (java_root / fixture).write_bytes(content)
        (vpe_root / vpe_fixture).write_bytes(content)
        return directory, root, java_root, vpe_root, fixture, vpe_fixture

    def entry(self, root: Path, path: str) -> dict[str, str]:
        candidate = root / path
        return {
            "path": path,
            "mode": self.mode(candidate),
            "blob": CONTRACT.git_blob(candidate, candidate.lstat().st_mode),
        }

    def test_tracked_symlink_type_is_validated_before_permissions(self):
        directory, root, java_root, vpe_root, _, vpe_fixture = self.fixture_roots()
        try:
            target = vpe_root / "target.txt"
            target.write_text("target", encoding="utf-8")
            link = vpe_root / "link.txt"
            os.symlink("target.txt", link)
            manifest = root / "manifest.json"
            manifest.write_text(json.dumps({
                "commit": "vpe-commit",
                "entries": [
                    self.entry(vpe_root, vpe_fixture),
                    self.entry(vpe_root, "target.txt"),
                    self.entry(vpe_root, "link.txt"),
                ],
            }), encoding="utf-8")
            self.assertEqual(0, self.run_validator(
                java_root, vpe_root, manifest, root / "evidence"))
        finally:
            directory.cleanup()

    def test_unmanifested_vpe_fixture_is_rejected(self):
        directory, root, java_root, vpe_root, _, _ = self.fixture_roots()
        try:
            other = vpe_root / "tracked.txt"
            other.write_text("tracked", encoding="utf-8")
            manifest = root / "manifest.json"
            manifest.write_text(json.dumps({
                "commit": "vpe-commit",
                "entries": [self.entry(vpe_root, "tracked.txt")],
            }), encoding="utf-8")
            with self.assertRaisesRegex(SystemExit, "not listed"):
                self.run_validator(java_root, vpe_root, manifest, root / "evidence")
        finally:
            directory.cleanup()


class Jdk17LintPinConsistencyTest(unittest.TestCase):
    """The lint-JVM pin must stay identical across all three gate surfaces (#64).

    The PMD measurement is only reproducible when the bootstrap script, the
    validator's enforced version, and the Makefile recipes agree on one JDK.
    """

    REPOSITORY_ROOT = ROOT.parent.parent

    def test_pinned_java_version_is_identical_across_surfaces(self):
        script = self.REPOSITORY_ROOT / "spike" / "scripts" / "bootstrap-jdk17.sh"
        self.assertTrue(script.is_file(), "bootstrap-jdk17.sh must exist")
        self.assertTrue(
            script.stat().st_mode & stat.S_IXUSR,
            "bootstrap-jdk17.sh must be executable",
        )
        script_text = script.read_text(encoding="utf-8")
        script_match = re.search(r'JDK17_JAVA_VERSION="([^"]+)"', script_text)
        self.assertIsNotNone(
            script_match, "bootstrap-jdk17.sh must define JDK17_JAVA_VERSION")
        validator = (
            self.REPOSITORY_ROOT / "tools" / "java-lint-maven-plugin" / "src"
            / "main" / "java" / "org" / "projectlightpath" / "javalint"
            / "JavaLintValidator.java")
        validator_match = re.search(
            r'ENFORCED_JAVA_VERSION = "([^"]+)"',
            validator.read_text(encoding="utf-8"),
        )
        self.assertIsNotNone(
            validator_match, "JavaLintValidator must define ENFORCED_JAVA_VERSION")
        self.assertEqual(
            script_match.group(1),
            validator_match.group(1),
            "bootstrap-jdk17.sh and JavaLintValidator disagree on the pinned JDK",
        )

    def test_lint_recipes_pin_the_jdk(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        recipes: dict[str, list[str]] = {}
        current = None
        for line in makefile.splitlines():
            stripped = line.strip()
            if (
                line
                and not line.startswith(("\t", " "))
                and ":" in line
                and "=" not in line.split(":", 1)[0]
            ):
                current = line.split(":", 1)[0].strip()
            elif line.startswith("\t") and current:
                recipes.setdefault(current, []).append(line)
        # Exact required binding: JDK_HOME comes from verification (the
        # JDK_BOOTSTRAP fallback is resolved and verified by the same call),
        # and both JAVA_HOME and PATH are derived from that verified home.
        verify_assignment = (
            'JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home '
            '"$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")"'
        )
        jdk_export = 'export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH"'
        for target in ("java-lint", "java-lint-report"):
            body = "\n".join(recipes.get(target, []))
            self.assertIn(
                verify_assignment,
                body,
                f"{target} recipe must bind JDK_HOME from verified bootstrap output",
            )
            self.assertIn(
                jdk_export,
                body,
                f"{target} recipe must derive JAVA_HOME and PATH from the verified JDK_HOME",
            )
            # Exact required order: verification, then the pinned export, then
            # Maven — a recipe that runs Maven before verification, or exports
            # an unverified home first, must fail this regression.
            self.assertLess(
                body.index(verify_assignment),
                body.index(jdk_export),
                f"{target} recipe must verify the JDK before exporting it",
            )
            self.assertLess(
                body.index(jdk_export),
                body.index('"$${MAVEN_BIN}"'),
                f"{target} recipe must export the pinned JAVA_HOME before running Maven",
            )


class CoverageReportOnFailureWiringTest(unittest.TestCase):
    """A failed test run must still produce the report AND fail the gate (#75)."""

    REPOSITORY_ROOT = ROOT.parent.parent

    def test_recipe_reports_on_failure_and_fails_regardless(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        recipes: dict[str, list[str]] = {}
        current = None
        for line in makefile.splitlines():
            if (
                line
                and not line.startswith(("\t", " "))
                and ":" in line
                and "=" not in line.split(":", 1)[0]
            ):
                current = line.split(":", 1)[0].strip()
            elif line.startswith("\t") and current:
                recipes.setdefault(current, []).append(line)
        body = "\n".join(recipes.get("adapter-coverage", []))
        anchors = [
            'PREP="ok"',                                     # prep failures exit 2
            "-B -ntp test -f pom.xml -Dtest.heap",
            "TEST_STATUS=$$?",                    # test failure captured, not chained away
            "generating the coverage report anyway for diagnosis",
            "org.jacoco:jacoco-maven-plugin:$(JACOCO_VERSION):report",
            "spike/scripts/check_coverage_floor.py",
            "GATE_STATUS=$$?",
            'if [ "$$TEST_STATUS" -ne 0 ] || [ "$$GATE_STATUS" -ne 0 ]',
            "exit 1",
        ]
        positions = []
        for anchor in anchors:
            self.assertIn(
                anchor, body, f"adapter-coverage lost fail-run reporting: {anchor}")
            positions.append(body.index(anchor))
        self.assertEqual(
            positions, sorted(positions),
            "adapter-coverage must capture test status, report, floor-check, "
            "then fail on either failure")


class CoverageFloorTest(unittest.TestCase):
    """Regression tests for the business-logic coverage floor check (#75)."""

    @classmethod
    def setUpClass(cls):
        # Lazy load: before GREEN_75_1 the module is absent, and only this
        # test class may go red (the rest of the lane must stay green).
        cls.floor = load_module("check_coverage_floor", "check_coverage_floor.py")

    @staticmethod
    def write_repo(directory: Path, sources: dict[str, str]) -> None:
        for relative, text in sources.items():
            path = directory / relative
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding="utf-8")

    @staticmethod
    def jacoco_report(packages: dict[str, dict[str, str]]) -> str:
        parts = ['<report name="adapter">']
        for package, sourcefiles in packages.items():
            parts.append(f'<package name="{package}">')
            for name, counters in sourcefiles.items():
                parts.append(f'<sourcefile name="{name}">{counters}</sourcefile>')
            parts.append("</package>")
        parts.append("</report>")
        return "".join(parts)

    @staticmethod
    def line_counter(missed: int, covered: int) -> str:
        return f'<counter type="LINE" missed="{missed}" covered="{covered}"/>'

    def floor_config(
        self,
        floor: float = 50.0,
        minimum_floor: float = 50.0,
        exclusions: list | None = None,
    ) -> str:
        return json.dumps(
            {
                "schemaVersion": 1,
                "metric": "line",
                "scope": "src/main/java minus reviewed exclusions",
                "floorPercent": floor,
                "minimumFloor": minimum_floor,
                "jacocoVersion": "0.8.13",
                "exclusions": exclusions or [],
                "baseline": {
                    "covered": 1,
                    "missed": 1,
                    "percent": 50.0,
                    "jacocoVersion": "0.8.13",
                    "jdk": "Temurin 17.0.21.1+2",
                },
            },
            indent=2,
        )

    def run_floor(self, directory: Path, report: Path, config: Path, evidence: Path):
        argv = [
            "check_coverage_floor.py",
            "--report", str(report),
            "--floor-config", str(config),
            "--evidence", str(evidence),
            "--repo-root", str(directory),
        ]
        with patch.object(sys, "argv", argv):
            return self.floor.main()

    def test_at_or_above_floor_passes_and_writes_evidence(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {
                "src/main/java/com/example/A.java": "class A {}\n",
                "src/main/java/com/example/B.java": "class B {}\n",
            })
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {
                    "A.java": self.line_counter(1, 1),
                    "B.java": self.line_counter(4, 0),
                },
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(
                floor=50.0,
                exclusions=[{
                    "path": "src/main/java/com/example/B.java",
                    "executableLines": 4,
                    "rationale": "CLI entry point",
                }],
            ), encoding="utf-8")
            evidence = directory / "coverage.json"

            self.assertEqual(0, self.run_floor(directory, report, config, evidence))
            result = json.loads(evidence.read_text(encoding="utf-8"))
            self.assertEqual(50.0, result["percentage"])
            self.assertEqual(1, result["covered"])
            self.assertEqual(2, result["executable"])

    def test_below_floor_fails_with_percentage(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {"A.java": self.line_counter(1, 1)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(floor=80.0, minimum_floor=50.0), encoding="utf-8")

            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

    def test_exclusion_leaves_numerator_and_denominator(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {
                "src/main/java/com/example/A.java": "class A {}\n",
                "src/main/java/com/example/B.java": "class B {}\n",
            })
            report_text = self.jacoco_report({
                "com/example": {
                    "A.java": self.line_counter(1, 1),
                    "B.java": self.line_counter(4, 0),
                },
            })
            report = directory / "jacoco.xml"
            report.write_text(report_text, encoding="utf-8")

            excluded = directory / "excluded.json"
            excluded.write_text(self.floor_config(exclusions=[{
                "path": "src/main/java/com/example/B.java",
                "executableLines": 4,
                "rationale": "CLI entry point",
            }]), encoding="utf-8")
            evidence = directory / "e1.json"
            self.assertEqual(0, self.run_floor(directory, report, excluded, evidence))
            with_exclusion = json.loads(evidence.read_text(encoding="utf-8"))

            unexcluded = directory / "unexcluded.json"
            unexcluded.write_text(self.floor_config(floor=10.0, minimum_floor=10.0), encoding="utf-8")
            evidence2 = directory / "e2.json"
            self.assertEqual(0, self.run_floor(directory, report, unexcluded, evidence2))
            without_exclusion = json.loads(evidence2.read_text(encoding="utf-8"))

            self.assertEqual(2, with_exclusion["executable"])
            self.assertEqual(6, without_exclusion["executable"])
            self.assertNotEqual(
                with_exclusion["percentage"], without_exclusion["percentage"])

    def test_vacuous_report_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {"A.java": self.line_counter(0, 0)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(), encoding="utf-8")

            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

    def test_missing_report_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            config = directory / "floor.json"
            config.write_text(self.floor_config(), encoding="utf-8")

            self.assertEqual(
                1,
                self.run_floor(
                    directory, directory / "absent.xml", config, directory / "c.json"))

    def test_unknown_exclusion_path_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {"A.java": self.line_counter(1, 1)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(exclusions=[{
                "path": "src/main/java/com/example/Typo.java",
                "executableLines": 3,
                "rationale": "typo",
            }]), encoding="utf-8")

            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

    def test_report_sourcefile_missing_from_repo_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {
                    "A.java": self.line_counter(1, 1),
                    "Ghost.java": self.line_counter(2, 0),
                },
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(), encoding="utf-8")

            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

    def test_exclusion_growth_beyond_recorded_baseline_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {
                "src/main/java/com/example/A.java": "class A {}\n",
                "src/main/java/com/example/B.java": "class B {}\n",
            })
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {
                    "A.java": self.line_counter(1, 1),
                    "B.java": self.line_counter(9, 0),
                },
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(exclusions=[{
                "path": "src/main/java/com/example/B.java",
                "executableLines": 4,
                "rationale": "CLI entry point",
            }]), encoding="utf-8")

            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

    def test_floor_below_recorded_minimum_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {"A.java": self.line_counter(1, 1)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(floor=40.0, minimum_floor=50.0), encoding="utf-8")

            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

    def test_repo_file_absent_from_report_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {
                "src/main/java/com/example/A.java": "class A {}\n",
                "src/main/java/com/example/C.java": "class C {}\n",
            })
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {"A.java": self.line_counter(1, 1)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(), encoding="utf-8")

            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

    def test_default_package_sourcefile_is_scoped(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/Root.java": "class Root {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "": {"Root.java": self.line_counter(1, 1)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(), encoding="utf-8")
            evidence = directory / "c.json"

            self.assertEqual(0, self.run_floor(directory, report, config, evidence))
            result = json.loads(evidence.read_text(encoding="utf-8"))
            self.assertEqual(2, result["executable"])

    def test_exclusion_shrink_is_allowed(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {
                "src/main/java/com/example/A.java": "class A {}\n",
                "src/main/java/com/example/B.java": "class B {}\n",
            })
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {
                    "A.java": self.line_counter(1, 1),
                    "B.java": self.line_counter(4, 0),
                },
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(exclusions=[{
                "path": "src/main/java/com/example/B.java",
                "executableLines": 10,
                "rationale": "shrank since review",
            }]), encoding="utf-8")

            self.assertEqual(0, self.run_floor(directory, report, config, directory / "c.json"))

    def test_strictly_above_floor_passes(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {"A.java": self.line_counter(0, 2)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(floor=50.0), encoding="utf-8")
            evidence = directory / "c.json"

            self.assertEqual(0, self.run_floor(directory, report, config, evidence))
            result = json.loads(evidence.read_text(encoding="utf-8"))
            self.assertEqual(100.0, result["percentage"])

    def test_stale_exclusion_in_report_but_not_repo_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {
                    "A.java": self.line_counter(1, 1),
                    "Deleted.java": self.line_counter(2, 0),
                },
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(exclusions=[{
                "path": "src/main/java/com/example/Deleted.java",
                "executableLines": 2,
                "rationale": "stale",
            }]), encoding="utf-8")

            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

    def test_non_numeric_floor_fails_cleanly(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {"A.java": self.line_counter(1, 1)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config().replace("50.0", '"high"'), encoding="utf-8")

            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

    def test_jacoco_version_mismatch_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {"A.java": self.line_counter(1, 1)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(), encoding="utf-8")
            argv = [
                "check_coverage_floor.py",
                "--report", str(report),
                "--floor-config", str(config),
                "--evidence", str(directory / "c.json"),
                "--repo-root", str(directory),
                "--jacoco-version", "0.8.12",
            ]
            with patch.object(sys, "argv", argv):
                self.assertEqual(1, self.floor.main())

    def test_non_finite_floor_is_rejected(self):
        for poison in ("NaN", "Infinity", "-Infinity", "101.0", "-1.0"):
            with self.subTest(poison=poison):
                with tempfile.TemporaryDirectory() as name:
                    directory = Path(name)
                    self.write_repo(
                        directory, {"src/main/java/com/example/A.java": "class A {}\n"})
                    report = directory / "jacoco.xml"
                    report.write_text(self.jacoco_report({
                        "com/example": {"A.java": self.line_counter(1, 1)},
                    }), encoding="utf-8")
                    config = directory / "floor.json"
                    config.write_text(
                        self.floor_config().replace('"floorPercent": 50.0',
                                                    f'"floorPercent": "{poison}"'),
                        encoding="utf-8")

                    self.assertEqual(
                        1, self.run_floor(directory, report, config, directory / "c.json"))


class CoverageLaneWiringTest(unittest.TestCase):
    """The coverage lane must stay wired: pinned JDK, agent, report, floor (#75)."""

    REPOSITORY_ROOT = ROOT.parent.parent

    @staticmethod
    def recipe(makefile: str, target: str) -> str:
        recipes: dict[str, list[str]] = {}
        current = None
        for line in makefile.splitlines():
            if (
                line
                and not line.startswith(("\t", " "))
                and ":" in line
                and "=" not in line.split(":", 1)[0]
            ):
                current = line.split(":", 1)[0].strip()
            elif line.startswith("\t") and current:
                recipes.setdefault(current, []).append(line)
        return "\n".join(recipes.get(target, []))

    def test_makefile_coverage_recipe_is_fully_wired_in_order(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        body = self.recipe(makefile, "adapter-coverage")
        anchors = [
            'JDK_HOME="$$(bash spike/scripts/bootstrap-jdk17.sh --verify-home '
            '"$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}")"',
            'export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH"',
            # clean must strictly precede the agent copy: a clean after the
            # copy deletes the agent jar the -javaagent flag points at.
            "clean dependency:copy -Dartifact=org.jacoco:org.jacoco.agent:$(JACOCO_VERSION)",
            "rm -f target/jacoco.exec",
            "-B -ntp test -f pom.xml -Dtest.heap",
            "-Djacoco.agent=",
            "org.jacoco:jacoco-maven-plugin:$(JACOCO_VERSION):report",
            "spike/scripts/check_coverage_floor.py",
        ]
        positions = []
        for anchor in anchors:
            self.assertIn(anchor, body, f"adapter-coverage recipe lost wiring: {anchor}")
            positions.append(body.index(anchor))
        self.assertEqual(
            positions,
            sorted(positions),
            "adapter-coverage recipe wiring is out of order: "
            "pin JDK -> export -> agent copy -> instrumented run -> report -> floor check",
        )

    def test_makefile_pins_the_jacoco_version(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        match = re.search(r'^JACOCO_VERSION \?= ([0-9.]+)$', makefile, re.MULTILINE)
        self.assertIsNotNone(match, "Makefile must define JACOCO_VERSION")
        config = json.loads(
            (self.REPOSITORY_ROOT / "config" / "coverage-floor.json").read_text(
                encoding="utf-8"))
        self.assertEqual(
            match.group(1),
            config["jacocoVersion"],
            "Makefile JACOCO_VERSION and coverage-floor.json jacocoVersion disagree",
        )

    def test_floor_config_is_valid_and_derived_from_measurement(self):
        config = json.loads(
            (self.REPOSITORY_ROOT / "config" / "coverage-floor.json").read_text(
                encoding="utf-8"))
        self.assertEqual(1, config["schemaVersion"])
        self.assertEqual("line", config["metric"])
        self.assertGreaterEqual(config["floorPercent"], config["minimumFloor"])
        baseline = config["baseline"]
        self.assertGreater(baseline["executable"], 0)
        self.assertEqual(
            round(baseline["covered"] * 100.0 / baseline["executable"], 2),
            baseline["percent"],
            "baseline percent must match its own counts",
        )
        self.assertGreaterEqual(
            baseline["percent"],
            config["floorPercent"],
            "floor must be derived from (not above) the measured baseline",
        )
        for entry in config["exclusions"]:
            self.assertTrue(entry.get("rationale", "").strip(), "exclusions need rationale")

    def test_ci_has_a_coverage_job_running_the_lane(self):
        workflow = (
            self.REPOSITORY_ROOT / ".github" / "workflows" / "ci.yml").read_text(
                encoding="utf-8")
        self.assertIn("adapter-coverage:", workflow)
        self.assertIn("make adapter-coverage", workflow)


if __name__ == "__main__":
    unittest.main()
