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

# Far-future expiry for clock-independent test fixtures.
FUTURE = "2099-01-01"


ROOT = Path(__file__).parent  # tools/gates/
GATES = ROOT  # alias for clarity


def load_module(name: str, filename: str):
    path = Path(filename) if os.path.isabs(filename) else ROOT / filename
    spec = importlib.util.spec_from_file_location(name, path)
    if spec is None or spec.loader is None:
        raise AssertionError(f"cannot load validator module: {filename}")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module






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
            "tools/gates/check_coverage_floor.py",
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
        # The test invocation must be ';'-terminated, not '&&'-chained: with
        # '&&' a failed test skips the TEST_STATUS assignment entirely.
        self.assertIn(
            'destfile=target/jacoco.exec"; \\\n\tTEST_STATUS=$$?',
            body,
            "a failed test run must still assign TEST_STATUS (no && before it)")


class CoverageFloorTest(unittest.TestCase):
    """Regression tests for the business-logic coverage floor check (#75)."""

    @classmethod
    def setUpClass(cls):
        # Lazy load: before GREEN_75_1 the module is absent, and only this
        # test class may go red (the rest of the lane must stay green).
        cls.floor = load_module("check_coverage_floor", str(ROOT / "check_coverage_floor.py"))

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

            import contextlib
            import io as _io
            stdout = _io.StringIO()
            with contextlib.redirect_stdout(stdout):
                status = self.run_floor(directory, report, config, directory / "c.json")
            self.assertEqual(1, status)
            self.assertIn("50.0000%", stdout.getvalue(),
                          "the diagnostic must show the measured percentage")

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

    def test_out_of_range_floor_rejected_isolated_from_other_guards(self):
        # floor=100.5 with minimumFloor=100 and a 100%-covered report: both
        # minimum-floor comparison and the coverage comparison both pass, so
        # ONLY the [0, 100] range check can fail this configuration.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(self.jacoco_report({
                "com/example": {"A.java": self.line_counter(0, 2)},
            }), encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(
                self.floor_config(floor=100.5, minimum_floor=100.0), encoding="utf-8")

            import contextlib
            import io as _io
            stderr = _io.StringIO()
            with contextlib.redirect_stderr(stderr):
                status = self.run_floor(directory, report, config, directory / "c.json")
            self.assertEqual(1, status)
            # Range rejection isolated: minimumFloor=100 with a 100%-covered
            # report means both other guards pass; ONLY the [0,100] range
            # check can fail this configuration.
            self.assertIn("[0, 100]", stderr.getvalue())

    def test_parse_percent_directly_rejects_out_of_range(self):
        for value in (-1.0, 101.0):
            with self.subTest(value=value):
                with self.assertRaisesRegex(
                    self.floor.CoverageFloorError,
                    r"finite percentage in \[0, 100\]",
                ):
                    self.floor.parse_percent(value, "floorPercent")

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


    def test_missing_line_counter_with_code_fails(self):
        """#12: sourcefile with INSTRUCTION counter but no LINE counter fails."""
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            self.write_repo(directory, {"src/main/java/com/example/A.java": "class A {}\n"})
            report = directory / "jacoco.xml"
            report.write_text(
                '<report><package name="com/example">'
                '<sourcefile name="A.java">'
                '<counter type="INSTRUCTION" missed="5" covered="10"/>'
                '</sourcefile></package></report>', encoding="utf-8")
            config = directory / "floor.json"
            config.write_text(self.floor_config(), encoding="utf-8")
            self.assertEqual(1, self.run_floor(directory, report, config, directory / "c.json"))

class TrivyignoreValidatorTest(unittest.TestCase):
    """Regression tests for the supply-chain triage file contract (#74)."""

    @classmethod
    def setUpClass(cls):
        cls.trivyignore = load_module("check_trivyignore", str(ROOT / "check_trivyignore.py"))

    def run_validator(self, text: str | None) -> int:
        with tempfile.TemporaryDirectory() as name:
            path = Path(name) / ".trivyignore.yaml"
            if text is not None:
                path.write_text(text, encoding="utf-8")
            argv = ["check_trivyignore.py", "--ignorefile", str(path)]
            with patch.object(sys, "argv", argv):
                return self.trivyignore.main()

    def test_valid_entry_with_future_expiry_and_statement_passes(self):
        self.assertEqual(0, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            f"    expired_at: {FUTURE}\n"
            "    statement: \"triaged: not reachable from the adapter\"\n"
        ))

    def test_missing_expired_at_fails(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            "    statement: \"no expiry\"\n"
        ))

    def test_missing_statement_fails(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            f"    expired_at: {FUTURE}\n"
        ))

    def test_expired_entry_fails(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            "    expired_at: 2020-01-01\n"
            "    statement: \"stale triage\"\n"
        ))

    def test_non_string_top_level_key_fails_cleanly(self):
        # RED_74_CR5/CR6: a YAML integer key must produce a violation, not a
        # TypeError from sorting mixed-type keys (CodeRabbit 4786570418).
        self.assertEqual(1, self.run_validator(
            "vulnerabilities: []\n"
            "1: unexpected\n"
            "unexpected: 1\n"
        ))

    def test_non_string_entry_key_fails_cleanly(self):
        # RED_74_CR5/CR6: same contract inside a triage entry.
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            f"    expired_at: {FUTURE}\n"
            "    statement: \"ok\"\n"
            "    1: unexpected\n"
            "    unexpected: 1\n"
        ))

    def test_quoted_date_only_expiry_fails(self):
        # RED_74_CR6: Trivy 0.72.0 decodes expired_at into time.Time via
        # yaml.v3; a QUOTED date-only string reaches Time.UnmarshalText,
        # which requires RFC3339 and rejects it — both scans would fail
        # after validation reported success (CodeRabbit quoted-date).
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            "    expired_at: \"2030-01-01\"\n"
            "    statement: \"quoted date\"\n"
        ))

    def test_expiry_equal_to_today_fails(self):
        # RED_74_CR6: Trivy prunes an entry at UTC midnight of expired_at,
        # so expiry-today is already stale for the scan (CodeRabbit).
        import datetime as _dt
        today = _dt.datetime.now(_dt.timezone.utc).date()
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            f"    expired_at: {today.isoformat()}\n"
            "    statement: \"expires today\"\n"
        ))

    def test_expiry_tomorrow_passes(self):
        # RED_74_CR6 counter-cell: tomorrow stays valid.
        import datetime as _dt
        tomorrow = _dt.datetime.now(_dt.timezone.utc).date() + _dt.timedelta(days=1)
        self.assertEqual(0, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            f"    expired_at: {tomorrow.isoformat()}\n"
            "    statement: \"still active\"\n"
        ))

    def test_unparsable_yaml_fails(self):
        self.assertEqual(1, self.run_validator("vulnerabilities: [unclosed\n"))

    def test_absent_file_passes(self):
        self.assertEqual(0, self.run_validator(None))

    def test_missing_id_fails(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            f"  - expired_at: {FUTURE}\n"
            "    statement: \"no id\"\n"
        ))

    def test_null_id_fails(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - id: null\n"
            f"    expired_at: {FUTURE}\n"
            "    statement: \"null id\"\n"
        ))

    def test_null_statement_fails(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            f"    expired_at: {FUTURE}\n"
            "    statement: null\n"
        ))

    def test_non_mapping_entry_fails(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - CVE-2026-0001\n"
        ))

    def test_non_list_vulnerabilities_fails(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities: not-a-list\n"
        ))

    def test_extra_top_level_keys_fail(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities: []\n"
            "misconfigured-field: true\n"
        ))

    def test_datetime_expired_at_fails(self):
        self.assertEqual(1, self.run_validator(
            "vulnerabilities:\n"
            "  - id: CVE-2026-0001\n"
            "    expired_at: 2030-01-01T00:00:00\n"
            "    statement: \"datetime not a date\"\n"
        ))


    def test_pyyaml_fallback_rejects_flow_style_suppression(self):
        """#13 SECURITY: compact flow-style entries must not pass without PyYAML."""
        import tools.gates.check_trivyignore as mod
        # Simulate: PyYAML unavailable, file has a compact suppression entry
        with tempfile.TemporaryDirectory() as name:
            path = Path(name) / ".trivyignore.yaml"
            path.write_text(
                "vulnerabilities: [{id: CVE-2026-54512, expired_at: 2030-01-01, "
                "statement: accepted}]\n", encoding="utf-8")
            # Temporarily disable PyYAML
            original = mod._PYYAML_AVAILABLE
            mod._PYYAML_AVAILABLE = False
            try:
                violations = mod.validate_ignorefile(path)
                self.assertTrue(len(violations) > 0,
                    "compact flow-style suppression must not pass without PyYAML")
            finally:
                mod._PYYAML_AVAILABLE = original

    def test_pyyaml_fallback_allows_two_line_empty(self):
        """#13: block-style empty list on separate lines passes without PyYAML."""
        import tools.gates.check_trivyignore as mod
        with tempfile.TemporaryDirectory() as name:
            path = Path(name) / ".trivyignore.yaml"
            path.write_text("vulnerabilities:\n[]\n", encoding="utf-8")
            original = mod._PYYAML_AVAILABLE
            mod._PYYAML_AVAILABLE = False
            try:
                violations = mod.validate_ignorefile(path)
                self.assertEqual([], violations)
            finally:
                mod._PYYAML_AVAILABLE = original

class SupplyChainScanFailClosedTest(unittest.TestCase):
    """The local scan target must fail closed when trivy is absent (#74)."""

    def test_missing_trivy_binary_fails_with_install_hint(self):
        result = subprocess.run(
            ["make", "supply-chain-scan", "TRIVY_BIN=/nonexistent-trivy"],
            capture_output=True,
            text=True,
            cwd=ROOT.parent.parent,
            timeout=120,
        )
        self.assertNotEqual(0, result.returncode)
        self.assertIn("trivy", (result.stdout + result.stderr).lower())
        self.assertIn(
            "install", (result.stdout + result.stderr).lower(),
            "the failure must carry an actionable install hint, not a silent skip",
        )


class LicenseInventoryGeneratorTest(unittest.TestCase):
    """Regression tests for the SBOM-derived attribution inventory (#86)."""

    @classmethod
    def setUpClass(cls):
        cls.inventory = load_module(
            "generate_license_inventory", "generate_license_inventory.py")

    @staticmethod
    def bom(components: list, timestamp: str = "2026-12-02T13:20:20Z") -> str:
        return json.dumps({
            "bomFormat": "CycloneDX",
            "specVersion": "1.6",
            "metadata": {"timestamp": timestamp},
            "components": components,
        })

    def test_component_renders_with_version_purl_and_license(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "guava", "version": "33.8.0-jre",
                "purl": "pkg:maven/com.google.guava/guava@33.8.0-jre?type=jar",
                "licenses": [{"license": {"id": "Apache-2.0"}}],
            }]), encoding="utf-8")
            status = None
            with patch.object(
                    sys, "argv",
                    ["generate_license_inventory.py", str(bom_path)]):
                status = self.inventory.main()
            output = self.inventory.render_inventory([bom_path])
        self.assertEqual(0, status)
        self.assertIn("guava", output)
        self.assertIn("33.8.0-jre", output)
        self.assertIn("Apache-2.0", output)
        self.assertIn("pkg:maven/com.google.guava/guava@33.8.0-jre", output)

    def test_output_is_pure_function_of_components(self):
        first = self.bom([
            {"name": "a", "version": "1", "purl": "pkg:maven/a@1",
             "licenses": [{"license": {"id": "MIT"}}]},
            {"name": "b", "version": "2", "purl": "pkg:maven/b@2",
             "licenses": [{"license": {"id": "Apache-2.0"}}]},
        ], timestamp="2026-12-02T13:20:20Z")
        second = self.bom([
            {"name": "b", "version": "2", "purl": "pkg:maven/b@2",
             "licenses": [{"license": {"id": "Apache-2.0"}}]},
            {"name": "a", "version": "1", "purl": "pkg:maven/a@1",
             "licenses": [{"license": {"id": "MIT"}}]},
        ], timestamp="2027-01-01T00:00:00Z")
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            one = directory / "one.json"
            two = directory / "two.json"
            one.write_text(first, encoding="utf-8")
            two.write_text(second, encoding="utf-8")
            self.assertEqual(
                self.inventory.render_inventory([one]),
                self.inventory.render_inventory([two]),
                "metadata.timestamp and component order must not affect output")

    def test_missing_license_fails_unless_annotated(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "mystery", "version": "1", "purl": "pkg:maven/mystery@1",
                "licenses": [],
            }]), encoding="utf-8")
            with patch.object(
                    sys, "argv",
                    ["generate_license_inventory.py", str(bom_path)]):
                self.assertEqual(1, self.inventory.main())

    def test_annotation_resolves_missing_license(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "mystery", "version": "1", "purl": "pkg:maven/mystery@1",
                "licenses": [],
            }]), encoding="utf-8")
            annotations = directory / "annotations.json"
            annotations.write_text(json.dumps({
                "pkg:maven/mystery@1": {
                    "license": "Apache-2.0",
                    "rationale": "upstream POM omits it",
                    "expired_at": FUTURE},
            }), encoding="utf-8")
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom_path),
                    "--annotations", str(annotations)]):
                self.assertEqual(0, self.inventory.main())
            output = self.inventory.render_inventory(
                [bom_path], annotations_path=annotations)
            self.assertIn("Apache-2.0", output)
            self.assertIn("upstream POM omits it", output)

    def test_expired_annotation_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "mystery", "version": "1", "purl": "pkg:maven/mystery@1",
                "licenses": [],
            }]), encoding="utf-8")
            annotations = directory / "annotations.json"
            annotations.write_text(json.dumps({
                "pkg:maven/mystery@1": {
                    "license": "Apache-2.0", "rationale": "stale",
                    "expired_at": "2020-01-01"},
            }), encoding="utf-8")
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom_path),
                    "--annotations", str(annotations)]):
                self.assertEqual(1, self.inventory.main())

    def test_multiple_license_entries_render_without_or_claim(self):
        # RED_86_CR2: a CycloneDX licenses list does not state how its
        # entries relate; rendering them as "OR (dual-licensed)" fabricates
        # an alternative relationship (CodeRabbit 4786570473). Replaces
        # test_dual_license_renders_or_marker, which encoded that claim.
        output = self.inventory.render_from_components([{
            "name": "jgrapht", "version": "1.5.3", "purl": "pkg:maven/jgrapht@1.5.3",
            "licenses": [
                {"license": {"id": "LGPL-2.1-only"}},
                {"license": {"name": "Eclipse Public License (EPL) 2.0",
                             "url": "http://www.eclipse.org/legal/epl-v20.html"}},
            ],
        }])
        self.assertIn("LGPL-2.1-only", output)
        self.assertIn("Eclipse Public License (EPL) 2.0", output)
        self.assertNotIn("dual-licensed", output)
        self.assertNotIn(" OR ", output)
        self.assertIn("LGPL-2.1-only;", output)

    def test_multiline_annotation_rationale_stays_on_one_row(self):
        # RED_86_CR2: line breaks in a rationale must not break the table
        # row (CodeRabbit 4786570427).
        output = self.inventory.render_cell("Reviewed upstream\nConfirmed declaration")
        self.assertNotIn("\n", output)

    def test_annotation_non_spdx_license_is_flagged(self):
        # RED_86_CR2: annotation licenses get the same not-normalized
        # marker as POM licenses (CodeRabbit 4786570462).
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "mystery", "version": "1", "purl": "pkg:maven/mystery@1",
                "licenses": [],
            }]), encoding="utf-8")
            annotations = directory / "annotations.json"
            annotations.write_text(json.dumps({
                "pkg:maven/mystery@1": {
                    "license": "GNU General Public License",
                    "rationale": "upstream POM omits it",
                    "expired_at": FUTURE},
            }), encoding="utf-8")
            output = self.inventory.render_inventory(
                [bom_path], annotations_path=annotations)
            self.assertIn("GNU General Public License", output)
            self.assertIn("name not SPDX-normalized", output)

    def test_annotation_spdx_license_renders_bare(self):
        # RED_86_CR2: bare identifiers stay bare (counter-cell of the flag).
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "mystery", "version": "1", "purl": "pkg:maven/mystery@1",
                "licenses": [],
            }]), encoding="utf-8")
            annotations = directory / "annotations.json"
            annotations.write_text(json.dumps({
                "pkg:maven/mystery@1": {
                    "license": "MIT",
                    "rationale": "upstream POM omits it",
                    "expired_at": FUTURE},
            }), encoding="utf-8")
            output = self.inventory.render_inventory(
                [bom_path], annotations_path=annotations)
            self.assertIn("MIT", output)
            self.assertNotIn("MIT (name not SPDX-normalized)", output)

    def test_invalid_spdx_name_gets_version_marker(self):
        output = self.inventory.render_from_components([{
            "name": "graph4j", "version": "1.0.8", "purl": "pkg:maven/graph4j@1.0.8",
            "licenses": [{"license": {
                "name": "GNU General Public License",
                "url": "http://www.gnu.org/licenses/"}}],
        }])
        self.assertIn("name not SPDX-normalized", output)

    def test_spdx_lookalike_name_is_flagged(self):
        output = self.inventory.render_from_components([{
            "name": "x", "version": "1", "purl": "pkg:maven/x@1",
            "licenses": [{"license": {"name": "Apache-2.0-like"}}],
        }])
        self.assertIn("name not SPDX-normalized", output)

    def test_known_spdx_name_form_renders_bare(self):
        output = self.inventory.render_from_components([{
            "name": "x", "version": "1", "purl": "pkg:maven/x@1",
            "licenses": [{"license": {"name": "Apache-2.0"}}],
        }])
        self.assertIn("Apache-2.0", output)
        self.assertNotIn("not SPDX-normalized", output)

    def test_malformed_expression_not_marked_spdx(self):
        # RED_86_CR3: "MIT OR" passes the token whitelist but is not a valid
        # SPDX expression (operand required on both sides of OR); it must not
        # carry the (SPDX expression) marker (CodeRabbit 4788880247).
        output = self.inventory.render_from_components([{
            "name": "x", "version": "1", "purl": "pkg:maven/x@1",
            "licenses": [{"expression": "MIT OR"}],
        }])
        self.assertNotIn("(SPDX expression)", output)
        self.assertIn("MIT OR", output)

    def test_null_license_name_fails_closed(self):
        # RED_86_CR3: {"license": {"name": null}} must not render as a
        # "None (...)" row that passes the gate (CodeRabbit 4788880256).
        with self.assertRaises(self.inventory.InventoryError):
            self.inventory.component_licenses({
                "name": "x", "purl": "pkg:maven/x@1",
                "licenses": [{"license": {"name": None}}],
            })

    def test_expression_license_renders(self):
        output = self.inventory.render_from_components([{
            "name": "x", "version": "1", "purl": "pkg:maven/x@1",
            "licenses": [{"expression": "MIT OR Apache-2.0"}],
        }])
        self.assertIn("MIT OR Apache-2.0", output)
        self.assertIn("SPDX expression", output)

    def test_expression_with_unknown_token_is_flagged(self):
        output = self.inventory.render_from_components([{
            "name": "x", "version": "1", "purl": "pkg:maven/x@1",
            "licenses": [{"expression": "MIT OR Some-Fake-License"}],
        }])
        self.assertIn("name not SPDX-normalized", output)
        self.assertNotIn("(SPDX expression)", output)

    def test_empty_expression_fails(self):
        with self.assertRaises(self.inventory.InventoryError):
            self.inventory.render_from_components([{
                "name": "x", "version": "1", "purl": "pkg:maven/x@1",
                "licenses": [{"expression": "  "}],
            }])

    def test_check_and_write_are_mutually_exclusive(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "g", "version": "1", "purl": "pkg:maven/g@1",
                "licenses": [{"license": {"id": "MIT"}}],
            }]), encoding="utf-8")
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom_path),
                    "--check", str(directory / "a.md"),
                    "--write", str(directory / "b.md")]):
                with self.assertRaises(SystemExit):
                    self.inventory.main()

    def test_write_mode_produces_the_rendered_content(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "guava", "version": "1", "purl": "pkg:maven/g@1",
                "licenses": [{"license": {"id": "Apache-2.0"}}],
            }]), encoding="utf-8")
            target = directory / "out.md"
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom_path),
                    "--write", str(target)]):
                self.assertEqual(0, self.inventory.main())
            self.assertEqual(
                self.inventory.render_inventory([bom_path]),
                target.read_text(encoding="utf-8"))

    def test_license_without_url_renders(self):
        output = self.inventory.render_from_components([{
            "name": "x", "version": "1", "purl": "pkg:maven/x@1",
            "licenses": [{"license": {"name": "Custom License"}}],
        }])
        self.assertIn("Custom License", output)

    def test_check_mode_detects_drift(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "guava", "version": "33.8.0-jre",
                "purl": "pkg:maven/com.google.guava/guava@33.8.0-jre?type=jar",
                "licenses": [{"license": {"id": "Apache-2.0"}}],
            }]), encoding="utf-8")
            expected = self.inventory.render_inventory([bom_path])
            committed = directory / "THIRD-PARTY-NOTICES.md"
            committed.write_text(expected + "\nhand-edited\n", encoding="utf-8")
            argv = ["generate_license_inventory.py", str(bom_path),
                    "--check", str(committed)]
            with patch.object(sys, "argv", argv):
                self.assertEqual(1, self.inventory.main())
            committed.write_text(expected, encoding="utf-8")
            with patch.object(sys, "argv", argv):
                self.assertEqual(0, self.inventory.main())

    def test_check_mode_with_absent_file_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "guava", "version": "1", "purl": "pkg:maven/g@1",
                "licenses": [{"license": {"id": "MIT"}}],
            }]), encoding="utf-8")
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom_path),
                    "--check", str(directory / "absent.md")]):
                self.assertEqual(1, self.inventory.main())

    def test_empty_components_bom_fails(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([]), encoding="utf-8")
            with patch.object(
                    sys, "argv",
                    ["generate_license_inventory.py", str(bom_path)]):
                self.assertEqual(1, self.inventory.main())

    def test_malformed_bom_fails_cleanly(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text("{not json", encoding="utf-8")
            with patch.object(
                    sys, "argv",
                    ["generate_license_inventory.py", str(bom_path)]):
                self.assertEqual(1, self.inventory.main())


    def test_bom_null_json_fails_cleanly(self):
        """#14: BOM containing JSON null fails with clean diagnostic, not traceback."""
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom = directory / "bom.json"
            bom.write_text("null", encoding="utf-8")
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom)]):
                try:
                    status = self.inventory.main()
                except Exception as error:
                    self.fail(f"must not raise uncaught {type(error).__name__}; "
                              "should return 1 with clean diagnostic")
                self.assertEqual(1, status)

    def test_expression_unbalanced_parens_flagged(self):
        """#15: unbalanced or empty-group parentheses are flagged, not SPDX-labeled."""
        for expr in ("(Apache-2.0 OR MIT", "Apache-2.0 ()", ")MIT("):
            with self.subTest(expr=expr):
                output = self.inventory.render_from_components([{
                    "name": "x", "version": "1", "purl": "pkg:maven/x@1",
                    "licenses": [{"expression": expr}],
                }])
                self.assertNotIn("(SPDX expression)", output,
                    f"unbalanced parens must not get SPDX label: {expr}")

    @staticmethod
    def _render_expression(expression: str) -> str:
        inventory = LicenseInventoryGeneratorTest.inventory
        return inventory.render_from_components([{
            "name": "x", "version": "1", "purl": "pkg:maven/x@1",
            "licenses": [{"expression": expression}],
        }])

    def test_paren_wrapping_operator_is_not_spdx(self):
        # RED_162 F2 (CodeRabbit on abandoned #148, finding 2): stripping
        # parens before the alternation check launders invalid SPDX — a
        # group must contain a complete expression, so a paren directly
        # after an operand (or opening with an operator) is invalid.
        for expr in (
            "MIT (OR Apache-2.0)",      # group opens with an operator
            "(OR MIT)",                 # top-level group opens with an operator
            "MIT(Apache-2.0)",          # adjacency: paren after operand
            "MIT WITH (Apache-2.0)",    # exception slot is not a group
        ):
            with self.subTest(expr=expr):
                output = self._render_expression(expr)
                self.assertNotIn("(SPDX expression)", output,
                    f"paren-misplaced expression must not get SPDX label: {expr}")

    def test_grouped_valid_expressions_are_spdx(self):
        # RED_162 F2 counter-cells: real grouping keeps the marker.
        for expr in (
            "MIT AND (Apache-2.0 OR GPL-2.0-only)",
            "(MIT OR Apache-2.0) AND GPL-2.0-only",
            "MIT OR (Apache-2.0)",
            "((MIT OR Apache-2.0))",
            "(MIT) OR Apache-2.0",
        ):
            with self.subTest(expr=expr):
                output = self._render_expression(expr)
                self.assertIn("(SPDX expression)", output,
                    f"valid grouped expression must keep the SPDX label: {expr}")

    def test_numeric_operand_is_not_spdx(self):
        # RED_162 F3 (CodeRabbit on abandoned #148, finding 3): arbitrary
        # numbers are not SPDX identifiers; the blanket digit exemption
        # laundered them through the known-id gate.
        for expr in ("MIT OR 2", "2", "MIT OR (2)", "Apache-2.0 AND 2"):
            with self.subTest(expr=expr):
                output = self._render_expression(expr)
                self.assertNotIn("(SPDX expression)", output,
                    f"numeric operand must not get the SPDX label: {expr}")

    def test_with_exception_argument_is_a_known_exception(self):
        # RED_162 F3: the token after WITH is a license-exception id and
        # must be validated as one — a known exception keeps the label,
        # anything else (including digits) is flagged.
        output = self._render_expression(
            "GPL-2.0-only WITH Classpath-exception-2.0")
        self.assertIn("(SPDX expression)", output,
            "a known license exception must keep the SPDX label")
        for expr in ("GPL-2.0-only WITH 2", "GPL-2.0-only WITH Some-Fake-Exception"):
            with self.subTest(expr=expr):
                output = self._render_expression(expr)
                self.assertNotIn("(SPDX expression)", output,
                    f"unknown exception argument must not get the SPDX label: {expr}")

    def test_annotation_recovers_unusable_license_entry(self):
        # RED_162 F4 (CodeRabbit on abandoned #148, finding 4): unusable
        # POM license data must not strand a matching unexpired
        # annotation — the annotation check has to come before the raise.
        unusable = [{"license": {"name": None}}]
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "broken", "version": "1", "purl": "pkg:maven/broken@1",
                "licenses": unusable,
            }]), encoding="utf-8")
            annotations = directory / "annotations.json"
            annotations.write_text(json.dumps({
                "pkg:maven/broken@1": {
                    "license": "Apache-2.0",
                    "rationale": "POM publishes unusable license data",
                    "expired_at": FUTURE},
            }), encoding="utf-8")
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom_path),
                    "--annotations", str(annotations)]):
                self.assertEqual(0, self.inventory.main())
            output = self.inventory.render_inventory(
                [bom_path], annotations_path=annotations)
            self.assertIn("Apache-2.0", output)
            self.assertIn("(annotated)", output)

    def test_annotation_recovers_unusable_license_id(self):
        # RED_162 F4: same recovery for a non-string 'id' (the other
        # unusable-entry shape component_licenses raises on).
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "broken", "version": "1", "purl": "pkg:maven/broken@1",
                "licenses": [{"license": {"id": 7}}],
            }]), encoding="utf-8")
            annotations = directory / "annotations.json"
            annotations.write_text(json.dumps({
                "pkg:maven/broken@1": {
                    "license": "MIT",
                    "rationale": "POM publishes unusable license data",
                    "expired_at": FUTURE},
            }), encoding="utf-8")
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom_path),
                    "--annotations", str(annotations)]):
                self.assertEqual(0, self.inventory.main())

    def test_unusable_license_entry_without_annotation_fails(self):
        # RED_162 F4 counter-cell: no annotation -> the failure stands.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                "name": "broken", "version": "1", "purl": "pkg:maven/broken@1",
                "licenses": [{"license": {"name": None}}],
            }]), encoding="utf-8")
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom_path)]):
                self.assertEqual(1, self.inventory.main())

    def test_mixed_operator_chain_is_not_spdx(self):
        # RED_162 review round 1: the SPDX ABNF restricts an
        # unparenthesized compound expression to ONE operator type, so
        # 'A OR B AND C' is not valid SPDX and must not carry the marker.
        output = self._render_expression(
            "MIT OR Apache-2.0 AND GPL-2.0-only")
        self.assertNotIn("(SPDX expression)", output,
            "mixed AND/OR chains must be parenthesized to be valid SPDX")
        # Counter-cells: single-operator chains and parenthesized mixes
        # keep the label.
        for expr in (
            "MIT AND Apache-2.0 AND GPL-2.0-only",
            "MIT OR Apache-2.0 OR GPL-2.0-only",
            "MIT OR (Apache-2.0 AND GPL-2.0-only)",
            "(MIT OR Apache-2.0) AND GPL-2.0-only",
        ):
            with self.subTest(expr=expr):
                self.assertIn(
                    "(SPDX expression)", self._render_expression(expr))

    def test_deeply_nested_expression_fails_typed_not_recursion(self):
        # RED_162 review round 1: pathological nesting must fail as a
        # flagged expression, not an uncaught RecursionError traceback
        # from the gate.
        expression = "(" * 2000 + "MIT" + ")" * 2000
        try:
            output = self._render_expression(expression)
        except RecursionError:
            self.fail("deep nesting must not raise RecursionError")
        self.assertNotIn("(SPDX expression)", output)

    def test_annotation_recovers_unusable_expression_entries(self):
        # RED_162 review round 1 (F4 open cells): the expression raise
        # shapes in component_licenses recover through an annotation the
        # same way unusable license entries do.
        for licenses in (None, [{"expression": "  "}], [{"expression": 5}]):
            with self.subTest(licenses=licenses):
                component_licenses = licenses if licenses is not None \
                    else [{"license": {"id": None}}]
                with tempfile.TemporaryDirectory() as name:
                    directory = Path(name)
                    bom_path = directory / "bom.json"
                    bom_path.write_text(self.bom([{
                        "name": "broken", "version": "1",
                        "purl": "pkg:maven/broken@1",
                        "licenses": component_licenses,
                    }]), encoding="utf-8")
                    annotations = directory / "annotations.json"
                    annotations.write_text(json.dumps({
                        "pkg:maven/broken@1": {
                            "license": "MIT",
                            "rationale": "POM publishes unusable data",
                            "expired_at": FUTURE},
                    }), encoding="utf-8")
                    with patch.object(sys, "argv", [
                            "generate_license_inventory.py", str(bom_path),
                            "--annotations", str(annotations)]):
                        self.assertEqual(0, self.inventory.main())

    def test_unknown_exception_inside_group_is_flagged(self):
        # RED_162 review round 1 (F2 x F3 interaction): an unknown
        # exception argument is flagged even inside a parenthesized group,
        # and a doubled WITH is structurally rejected.
        for expr in (
            "MIT OR (GPL-2.0-only WITH 2)",
            "MIT WITH Classpath-exception-2.0 WITH 2",
        ):
            with self.subTest(expr=expr):
                output = self._render_expression(expr)
                self.assertNotIn("(SPDX expression)", output)

    def test_empty_annotation_key_fails(self):
        # RED_162 review round 1: an annotation keyed by the empty string
        # would match every purl-less component; it is meaningless and
        # must be rejected at load time.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            bom_path = directory / "bom.json"
            bom_path.write_text(self.bom([{
                # purl-less: str(component.get("purl", "")) is "", the
                # key an empty-string annotation would match.
                "name": "mystery", "version": "1",
                "licenses": [],
            }]), encoding="utf-8")
            annotations = directory / "annotations.json"
            annotations.write_text(json.dumps({
                "": {
                    "license": "MIT",
                    "rationale": "empty key",
                    "expired_at": FUTURE},
            }), encoding="utf-8")
            with patch.object(sys, "argv", [
                    "generate_license_inventory.py", str(bom_path),
                    "--annotations", str(annotations)]):
                self.assertEqual(1, self.inventory.main())

class LicenseInventoryWiringTest(unittest.TestCase):
    """The license-inventory lane must stay wired (#86)."""

    REPOSITORY_ROOT = ROOT.parent.parent

    @staticmethod
    def _recipe(makefile: str, target: str) -> str:
        recipes = {}
        current = None
        for line in makefile.splitlines():
            if line and not line.startswith(("\t", " ")) and ":" in line \
                    and "=" not in line.split(":", 1)[0]:
                current = line.split(":", 1)[0].strip()
            elif line.startswith("\t") and current:
                recipes.setdefault(current, []).append(line)
        return "\n".join(recipes.get(target, []))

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

    def test_check_target_never_writes_and_covers_both_boms(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        body = self.recipe(makefile, "license-inventory")
        self.assertIn("target/bom.json tools/java-lint-maven-plugin/target/bom.json", body)
        self.assertIn("--annotations config/license-annotations.json", body)
        self.assertIn("--check THIRD-PARTY-NOTICES.md", body)
        self.assertNotIn("--write", body, "the drift gate must never write the repo file")
        # The check and write targets share one BOM-generation prerequisite so
        # they can never diverge on how the BOMs are produced.
        header = [
            line for line in makefile.splitlines()
            if line.startswith("license-inventory:")
        ][0]
        self.assertIn("license-inventory-boms", header)
        shared = self.recipe(makefile, "license-inventory-boms")
        self.assertIn("bootstrap-jdk17.sh --verify-home", shared)
        self.assertEqual(2, shared.count("makeAggregateBom"), "both poms")

    def test_write_target_is_separate(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        body = self.recipe(makefile, "license-inventory-write")
        self.assertIn("--write THIRD-PARTY-NOTICES.md", body)
        header = [
            line for line in makefile.splitlines()
            if line.startswith("license-inventory-write:")
        ][0]
        self.assertIn("license-inventory-boms", header)

    def test_ci_checks_drift_and_committed_file_is_generated(self):
        workflow = (
            self.REPOSITORY_ROOT / ".github" / "workflows" / "ci.yml").read_text(
                encoding="utf-8")
        self.assertIn("make license-inventory", workflow)
        committed = (self.REPOSITORY_ROOT / "THIRD-PARTY-NOTICES.md")
        self.assertTrue(committed.is_file(), "the inventory must be committed")
        header = committed.read_text(encoding="utf-8")[:200]
        self.assertIn("GENERATED by tools/gates/generate_license_inventory.py", header)


    def test_license_boms_exclude_provided_scope(self):
        """#9: license-inventory-boms recipe excludes provided/system scope."""
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        body = self._recipe(makefile, "license-inventory-boms")
        self.assertIn("-DincludeProvidedScope=false", body,
            "license BOMs must exclude provided scope")
        self.assertIn("-DincludeSystemScope=false", body,
            "license BOMs must exclude system scope")

class SupplyChainWiringTest(unittest.TestCase):
    """The supply-chain lane must stay wired: SBOMs, scan flags, CI, Dependabot (#74)."""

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

    def test_scan_recipe_carries_every_gate_flag(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        body = self.recipe(makefile, "supply-chain-scan")
        ordered_anchors = [
            "command -v",                      # fail-closed trivy check first
            "tools/gates/check_trivyignore.py",
            "$(MAKE) supply-chain-sbom",       # freshness: SBOM rebuilt in-recipe
            "SBOM_STATUS=$$?",                 # SBOM failure skips scans
            "sbom target/bom-with-tests.json", # adapter with-tests BOM scanned first
            "SCAN_ROOT=$$?",                   # adapter failure captured, not chained
            "sbom tools/java-lint-maven-plugin/target/bom-with-tests.json",
            "SCAN_TOOLS=$$?",
            'if [ "$$SCAN_ROOT" -ne 0 ] || [ "$$SCAN_TOOLS" -ne 0 ]',
        ]
        positions = []
        for anchor in ordered_anchors:
            self.assertIn(anchor, body, f"supply-chain-scan lost wiring: {anchor}")
            positions.append(body.index(anchor))
        self.assertEqual(
            positions, sorted(positions), "supply-chain-scan wiring is out of order")
        for flag, expected in (
            ("--severity $(TRIVY_SEVERITIES)", 2),
            ("--exit-code 1", 2),
            ("--ignorefile .trivyignore.yaml --format json", 2),
        ):
            self.assertEqual(
                expected, body.count(flag), f"both scan invocations must carry {flag}")

    def test_severity_gate_includes_medium(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        match = re.search(
            r'^TRIVY_SEVERITIES \?= ([A-Z,]+)$', makefile, re.MULTILINE)
        self.assertIsNotNone(match, "Makefile must define TRIVY_SEVERITIES")
        self.assertEqual({"MEDIUM", "HIGH", "CRITICAL"}, set(match.group(1).split(",")))

    def test_sbom_recipe_scans_both_poms_under_pinned_jdk(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        body = self.recipe(makefile, "supply-chain-sbom")
        self.assertIn("bootstrap-jdk17.sh --verify-home", body)
        self.assertIn("export JAVA_HOME=\"$$JDK_HOME\"", body)
        self.assertIn("org.cyclonedx:cyclonedx-maven-plugin:$(CYCLONEDX_VERSION)", body)
        # Four BOMs: runtime + with-tests for each pom — the scan needs the
        # test-scoped superset (issue acceptance), the license inventory the
        # runtime-only trees.
        self.assertEqual(4, body.count("makeAggregateBom"), "both poms, both scopes")
        self.assertEqual(
            2, body.count("-DincludeTestScope=true -DoutputName=bom-with-tests"))

    def test_trivy_installer_action_is_digest_pinned_with_version_comment(self):
        workflow = (
            self.REPOSITORY_ROOT / ".github" / "workflows" / "ci.yml").read_text(
                encoding="utf-8")
        match = re.search(
            r'uses: aquasecurity/setup-trivy@([0-9a-f]{40}) # (v[0-9.]+)',
            workflow)
        self.assertIsNotNone(
            match,
            "setup-trivy must be pinned by full commit SHA with a version comment")
        self.assertNotIn(
            "aquasecurity/trivy-action@",
            workflow,
            "trivy-action has no install-only mode; setup-trivy is the installer")
        self.assertIn("version: v0.72.0", workflow,
                     "Trivy version must be pinned (v-prefixed tag: the install "
                     "script resolves /releases/<tag> literally)")
        self.assertIn("make supply-chain-scan", workflow)

    def test_dependabot_covers_maven_and_actions(self):
        dependabot = (
            self.REPOSITORY_ROOT / ".github" / "dependabot.yml").read_text(
                encoding="utf-8")
        self.assertEqual(2, dependabot.count("package-ecosystem: maven"))
        self.assertIn("package-ecosystem: github-actions", dependabot)
        self.assertIn("directory: /tools/java-lint-maven-plugin", dependabot)

    def test_known_vulnerable_pins_are_absent_and_remediations_exist(self):
        # Blacklist the historically vulnerable versions (not exact current
        # pins) so legitimate Dependabot upgrades pass; the Trivy lane is the
        # enforcement for future vulnerable versions.
        root = (self.REPOSITORY_ROOT / "pom.xml").read_text(encoding="utf-8")
        tools = (
            self.REPOSITORY_ROOT / "tools" / "java-lint-maven-plugin"
            / "pom.xml").read_text(encoding="utf-8")
        for text in (root, tools):
            self.assertNotIn("<jackson.version>2.17.2</jackson.version>", text)
            self.assertRegex(text, r"<jackson.version>[0-9][^<]*</jackson.version>")
        self.assertRegex(root, r"guava</artifactId>\s*<version>[^<]+")
        self.assertNotIn("<version>33.6.0-jre</version>", root)
        self.assertRegex(
            tools, r"plexus-utils</artifactId>\s*<version>[^<]+")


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
            "tools/gates/check_coverage_floor.py",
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
        unrounded = baseline["covered"] * 100.0 / baseline["executable"]
        self.assertGreaterEqual(
            unrounded,
            config["floorPercent"],
            "floor must be derived from (not above) the unrounded measured baseline",
        )
        for entry in config["exclusions"]:
            self.assertTrue(entry.get("rationale", "").strip(), "exclusions need rationale")

    def test_ci_has_a_coverage_job_running_the_lane(self):
        workflow = (
            self.REPOSITORY_ROOT / ".github" / "workflows" / "ci.yml").read_text(
                encoding="utf-8")
        self.assertIn("adapter-coverage:", workflow)
        self.assertIn("make adapter-coverage", workflow)


class SurefireLaneCheckTest(unittest.TestCase):
    """Boundary matrix for the surefire lane visibility guard (#164, #187).

    Policy (owner direction, 2026-12-08): the NUMBER of tests is not a
    quality measure anywhere — adequacy is the coverage floor's job — so
    the guard's only contract is VISIBILITY: the lane's execution is
    present, ran at least one test, and nothing failed or was skipped.
    The guard's core operations are glob filtering (TEST-*.xml only)
    and count SUMMATION across files; the matrix covers each operation
    alone and their pairwise interaction, plus the attribute boundaries
    (missing, empty, non-numeric) the repo's own CoverageFloorTest
    analogs cover.
    """

    @classmethod
    def setUpClass(cls):
        cls.lane = load_module(
            "check_surefire_lane", str(GATES / "check_surefire_lane.py"))

    @staticmethod
    def report(counts: str, name: str = "com.example.LaneTest") -> str:
        return (
            f'<?xml version="1.0" encoding="UTF-8"?>'
            f'<testsuite name="{name}" tests="{counts}" failures="0" '
            f'errors="0" skipped="0" timestamp="2026-12-05T00:00:00Z">'
            f"<testcase name=\"ok()\" classname=\"{name}\"/>"
            f"</testsuite>"
        )

    def run_lane(self, directory: Path | None) -> int:
        argv = [
            "check_surefire_lane.py",
            "--reports", str(directory),
        ]
        with patch.object(sys, "argv", argv):
            return self.lane.main()

    def test_happy_path_single_file_passes(self):
        # Cell 1: one report, 3/0/0/0.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                self.report("3"), encoding="utf-8")
            self.assertEqual(0, self.run_lane(directory))

    def test_absent_report_directory_fails(self):
        # Cell 2: the silently-skipped-execution case.
        with tempfile.TemporaryDirectory() as name:
            self.assertEqual(
                1, self.run_lane(Path(name) / "absent-reports"))

    def test_directory_without_reports_fails(self):
        # Cell 3: present but empty.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            directory.mkdir(exist_ok=True)
            self.assertEqual(1, self.run_lane(directory))

    def test_failures_fail(self):
        # Cell 4.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                self.report("3").replace('failures="0"', 'failures="1"'),
                encoding="utf-8")
            self.assertEqual(1, self.run_lane(directory))

    def test_errors_fail(self):
        # Cell 5.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                self.report("3").replace('errors="0"', 'errors="1"'),
                encoding="utf-8")
            self.assertEqual(1, self.run_lane(directory))

    def test_skipped_fails(self):
        # Cell 6: a skipped test is a silent lane reduction.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                self.report("3").replace('skipped="0"', 'skipped="1"'),
                encoding="utf-8")
            self.assertEqual(1, self.run_lane(directory))

    def test_any_nonzero_count_passes(self):
        # Cells 7-8 (policy change, 2026-12-08): the COUNT is not a
        # quality measure — a smaller or larger lane is not a guard
        # failure. Two files and four files both pass; only a ZERO-test
        # run is a silently skipped lane.
        for counts in ("2", "4"):
            with tempfile.TemporaryDirectory() as name:
                directory = Path(name)
                (directory / "TEST-com.example.LaneTest.xml").write_text(
                    self.report(counts), encoding="utf-8")
                self.assertEqual(0, self.run_lane(directory), counts)

    def test_malformed_xml_fails(self):
        # Cell 9.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                "<testsuite unclosed", encoding="utf-8")
            self.assertEqual(1, self.run_lane(directory))

    def test_multiple_files_summing_passes(self):
        # Cell 10: summation is the core operation; single-file cells alone
        # do not cover it.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.FirstTest.xml").write_text(
                self.report("1", "com.example.FirstTest"), encoding="utf-8")
            (directory / "TEST-com.example.SecondTest.xml").write_text(
                self.report("2", "com.example.SecondTest"), encoding="utf-8")
            self.assertEqual(0, self.run_lane(directory))

    def test_failure_in_second_file_fails(self):
        # Cell 11: pairwise summation x failure location.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.FirstTest.xml").write_text(
                self.report("1", "com.example.FirstTest"), encoding="utf-8")
            (directory / "TEST-com.example.SecondTest.xml").write_text(
                self.report("2", "com.example.SecondTest").replace(
                    'failures="0"', 'failures="1"'),
                encoding="utf-8")
            self.assertEqual(1, self.run_lane(directory))

    def test_non_numeric_count_attribute_fails(self):
        # Cell 12a.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                self.report("abc"), encoding="utf-8")
            self.assertEqual(1, self.run_lane(directory))

    def test_missing_count_attribute_fails(self):
        # Cell 12b.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                self.report("3").replace(' tests="3"', ""), encoding="utf-8")
            self.assertEqual(1, self.run_lane(directory))

    def test_empty_count_attribute_fails(self):
        # Cell 12c.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                self.report(""), encoding="utf-8")
            self.assertEqual(1, self.run_lane(directory))

    def test_non_report_file_is_ignored(self):
        # Cell 13: surefire bookkeeping files must not crash the guard.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                self.report("3"), encoding="utf-8")
            (directory / "junit-platform-events.log").write_text(
                "not a report", encoding="utf-8")
            self.assertEqual(0, self.run_lane(directory))

    def test_decoy_file_alongside_summing_reports_passes(self):
        # Cell 14: pairwise glob filtering x summation, plus the glob's own
        # boundary — a file named exactly TEST-.xml (empty stem) is ignored.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.FirstTest.xml").write_text(
                self.report("1", "com.example.FirstTest"), encoding="utf-8")
            (directory / "TEST-com.example.SecondTest.xml").write_text(
                self.report("2", "com.example.SecondTest"), encoding="utf-8")
            (directory / "TEST-.xml").write_text(
                "<testsuite tests='999'/>", encoding="utf-8")
            (directory / "junit-platform-events.log").write_text(
                "not a report", encoding="utf-8")
            self.assertEqual(0, self.run_lane(directory))

    def test_zero_tests_fails(self):
        # The retained core of the old cells 7-8 and the
        # negative/zero-expected cells: a well-formed report with ZERO
        # tests is a silently skipped lane, not a green one — the count
        # is not a quality measure, but EMPTINESS is a visibility
        # failure.
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name)
            (directory / "TEST-com.example.LaneTest.xml").write_text(
                self.report("0"), encoding="utf-8")
            self.assertEqual(1, self.run_lane(directory))


class Java25LaneWiringTest(unittest.TestCase):
    """The JDK 25 lane must stay wired: pin, recipe, pom, CI (#164).

    Textual-anchor regressions in the Jdk17LintPinConsistencyTest /
    CoverageLaneWiringTest style. The lane guard is VISIBILITY-only
    (fail on a zero-test run; #187 policy change, 2026-12-08): the
    number of tests is not a quality measure, so the recipe pins the
    ABSENCE of an exact expected-test count, never its value.
    """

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

    def test_java25_recipe_is_fully_wired_in_order(self):
        makefile = (self.REPOSITORY_ROOT / "Makefile").read_text(encoding="utf-8")
        phony = makefile.split(".PHONY:", 1)[1].splitlines()[0]
        self.assertIn("java25-e2e", phony.split(), "java25-e2e must be .PHONY")
        body = self.recipe(makefile, "java25-e2e")
        anchors = [
            "rm -rf target/surefire-reports-java25",  # freshness: guard cannot
                                                      # pass on a stale run
            'JDK_HOME="$$(bash spike/scripts/bootstrap-jdk25.sh --verify-home '
            '"$${JDK25_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk25.sh)}")"',
            'export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH"',
            "-B -ntp test -f pom.xml -Djava25.skip=false",
            "-Dtest=Java25EndToEndTest,Java25ResolverAccuracyTest",
            "tools/gates/check_surefire_lane.py",
        ]
        positions = []
        for anchor in anchors:
            self.assertIn(anchor, body, f"java25-e2e recipe lost wiring: {anchor}")
            positions.append(body.index(anchor))
        self.assertEqual(
            positions, sorted(positions),
            "java25-e2e recipe wiring is out of order: clean reports -> "
            "verify JDK 25 -> export -> maven lane -> zero-test guard")
        # The lane must never mask an empty run (AGENTS: incomplete scans
        # must be visible).
        self.assertNotIn(
            "failIfNoSpecifiedTests=false", body,
            "the java25 lane must fail loudly when -Dtest matches nothing")
        # Policy (owner direction, 2026-12-08): the NUMBER of tests is
        # not a quality measure — the guard is visibility-only (fail on
        # a zero-test run), so the recipe must not pass an exact
        # expected-test count.
        self.assertNotIn(
            "--expected-tests", body,
            "the java25 lane guard is visibility-only; an exact test "
            "count is a quality measure and belongs to no gate")

    def test_pom_excludes_and_skips_the_lane_by_default(self):
        pom = (self.REPOSITORY_ROOT / "pom.xml").read_text(encoding="utf-8")
        self.assertIn(
            "<excludedGroups>large-archive,sootup,java25</excludedGroups>",
            pom, "default-test must exclude the java25 group (count isolation)")
        self.assertRegex(
            pom, r"<java25\.skip>true</java25\.skip>",
            "the java25.skip property must default to skipping the lane")
        java25_execution = re.search(
            r"<id>java25-test</id>.*?</execution>", pom, re.DOTALL)
        self.assertIsNotNone(java25_execution, "pom must define java25-test")
        execution = java25_execution.group(0)
        for anchor in (
            "<groups>java25</groups>",
            "<skip>${java25.skip}</skip>",
            "-Xmx4g -Djunit.jupiter.execution.parallel.config.fixed.parallelism=1",
            "surefire-reports-java25",
        ):
            self.assertIn(
                anchor, execution, f"java25-test execution lost wiring: {anchor}")

    def test_bootstrap_pins_are_consistent_and_jdk17_pin_untouched(self):
        # Hard constraint #1: the 25 lane is a behavior lane; the lint
        # measurement pin stays Temurin 17.0.21.1.
        script25 = (
            self.REPOSITORY_ROOT / "spike" / "scripts"
            / "bootstrap-jdk25.sh").read_text(encoding="utf-8")
        self.assertRegex(
            script25, r'JDK25_JAVA_VERSION="25\.0\.5\.1"')
        self.assertRegex(script25, r'JDK25_BUILD="2"')
        script17 = (
            self.REPOSITORY_ROOT / "spike" / "scripts"
            / "bootstrap-jdk17.sh").read_text(encoding="utf-8")
        self.assertRegex(
            script17, r'JDK17_JAVA_VERSION="17\.0\.21\.1"',
            "the java-lint measurement pin must stay Temurin 17.0.21.1")

    def test_ci_has_a_java25_lane_job_with_no_measurement_steps(self):
        workflow_path = self.REPOSITORY_ROOT / ".github" / "workflows" / "ci.yml"
        workflow = workflow_path.read_text(encoding="utf-8")
        self.assertIn("java25-e2e:", workflow)
        self.assertIn("make java25-e2e", workflow)
        # The job block only (from the job key to the next job key or EOF).
        job = re.search(
            r"^  java25-e2e:.*?(?=^  \w[\w-]*:|\Z)",
            workflow, re.MULTILINE | re.DOTALL)
        self.assertIsNotNone(job, "ci.yml must define the java25-e2e job")
        block = job.group(0)
        self.assertIn("persist-credentials: false", block)
        self.assertIn("if: always()", block)
        self.assertIn("target/surefire-reports-java25", block)
        # Never a measurement lane: no step of the job may run PMD or the
        # lint lane (the job carries no comment text mentioning either).
        # Case-insensitive: a `run: PMD ...` or a mixed-case action name
        # must fail the regression just like lowercase would.
        run_uses = re.findall(r"(?:run|uses):\s*(.+)", block)
        for command in run_uses:
            self.assertNotRegex(
                command, re.compile(r"pmd", re.IGNORECASE),
                "the 25 lane is never a measurement lane")
            self.assertNotIn(
                "java-lint", command.lower(),
                "the 25 lane must not run the lint (measurement) lane")


if __name__ == "__main__":
    unittest.main()
