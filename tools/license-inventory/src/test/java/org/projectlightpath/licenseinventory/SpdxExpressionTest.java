package org.projectlightpath.licenseinventory;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SPDX expression validation cells, ported from the Python gate's
 * test_validators.py (#86 cells + #148/#162 finding cells + review-round
 * hardening cells).
 */
class SpdxExpressionTest {

    private static boolean spdxLabeled(String expression) {
        return SpdxExpressions.display(expression).contains("(SPDX expression)");
    }

    @Test
    void validAlternationIsSpdx() {
        assertTrue(spdxLabeled("MIT OR Apache-2.0"));
    }

    @Test
    void malformedExpressionNotMarkedSpdx() {
        // RED_86_CR3: "MIT OR" passes a token whitelist but is not valid
        // SPDX; it must not carry the marker.
        assertFalse(spdxLabeled("MIT OR"));
    }

    @Test
    void unbalancedParensFlagged() {
        for (String expr : List.of("(Apache-2.0 OR MIT", "Apache-2.0 ()", ")MIT(")) {
            assertFalse(spdxLabeled(expr), "unbalanced parens must not get SPDX label: " + expr);
        }
    }

    @Test
    void parenWrappingOperatorIsNotSpdx() {
        // RED_162 F2: a group must contain a complete expression, so a
        // paren directly after an operand (or opening with an operator)
        // is invalid — paren-stripping laundered these shapes.
        for (String expr : List.of(
                "MIT (OR Apache-2.0)",
                "(OR MIT)",
                "MIT(Apache-2.0)",
                "MIT WITH (Apache-2.0)")) {
            assertFalse(spdxLabeled(expr), "paren-misplaced expression: " + expr);
        }
    }

    @Test
    void groupedValidExpressionsAreSpdx() {
        for (String expr : List.of(
                "MIT AND (Apache-2.0 OR GPL-2.0-only)",
                "(MIT OR Apache-2.0) AND GPL-2.0-only",
                "MIT OR (Apache-2.0)",
                "((MIT OR Apache-2.0))",
                "(MIT) OR Apache-2.0")) {
            assertTrue(spdxLabeled(expr), "valid grouped expression: " + expr);
        }
    }

    @Test
    void numericOperandIsNotSpdx() {
        // RED_162 F3: arbitrary numbers are not SPDX identifiers.
        for (String expr : List.of("MIT OR 2", "2", "MIT OR (2)", "Apache-2.0 AND 2")) {
            assertFalse(spdxLabeled(expr), "numeric operand: " + expr);
        }
    }

    @Test
    void withExceptionArgumentIsAKnownException() {
        assertTrue(spdxLabeled("GPL-2.0-only WITH Classpath-exception-2.0"),
                "a known license exception must keep the SPDX label");
        assertFalse(spdxLabeled("GPL-2.0-only WITH 2"));
        assertFalse(spdxLabeled("GPL-2.0-only WITH Some-Fake-Exception"));
    }

    @Test
    void unknownTokenIsFlagged() {
        String display = SpdxExpressions.display("MIT OR Some-Fake-License");
        assertTrue(display.contains("name not SPDX-normalized"));
        assertFalse(display.contains("(SPDX expression)"));
    }

    @Test
    void mixedOperatorChainIsSpdx() {
        // Thread-7 correction (adversarial plan review round 1): the
        // SPDX 2.3 ABNF recurses on BOTH operators
        // (compound-expression "AND"/"OR" compound-expression) and D.4.5
        // defines their precedence (WITH < AND < OR), giving
        // 'LGPL-2.1-only OR BSD-3-Clause AND MIT' as an explicit VALID
        // example — so an unparenthesized mixed chain is valid SPDX and
        // keeps the marker (1:1 Python-gate parity). The former
        // single-operator restriction was a false negative about
        // spec-valid input.
        assertTrue(spdxLabeled("MIT OR Apache-2.0 AND GPL-2.0-only"));
        for (String expr : List.of(
                "MIT AND Apache-2.0 AND GPL-2.0-only",
                "MIT OR Apache-2.0 OR GPL-2.0-only",
                "MIT OR (Apache-2.0 AND GPL-2.0-only)",
                "(MIT OR Apache-2.0) AND GPL-2.0-only")) {
            assertTrue(spdxLabeled(expr), "still-valid forms: " + expr);
        }
    }

    @Test
    void deeplyNestedExpressionFailsTypedNotRecursion() {
        String expression = "(".repeat(2000) + "MIT" + ")".repeat(2000);
        String display;
        try {
            display = SpdxExpressions.display(expression);
        } catch (StackOverflowError error) {
            throw new AssertionError("deep nesting must fail typed, not StackOverflowError", error);
        }
        assertFalse(display.contains("(SPDX expression)"));
    }

    @Test
    void unknownExceptionInsideGroupIsFlagged() {
        // Review round 1 (F2 x F3 interaction).
        assertFalse(spdxLabeled("MIT OR (GPL-2.0-only WITH 2)"));
        assertFalse(spdxLabeled("MIT WITH Classpath-exception-2.0 WITH 2"));
    }
}
