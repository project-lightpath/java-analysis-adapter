package org.projectlightpath.licenseinventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * SPDX expression validation for the license inventory gate (#203, ported
 * from the Python gate; the #148/#162 finding fixes are included).
 *
 * <p>Untrusted expression strings must not be laundered into SPDX-labeled
 * rows: every license token must be a known SPDX id, the token after WITH
 * must be a known SPDX exception id (never an arbitrary number), and the
 * grammar — including grouping parentheses — must be valid. Anything else
 * renders with a not-normalized or not-valid marker instead.
 */
public final class SpdxExpressions {

    /** SPDX ids known to this dependency set (extend when a new id appears in a BOM). */
    public static final Set<String> KNOWN_SPDX_IDS = Set.of(
            "Apache-2.0", "MIT", "BSD-3-Clause", "BSD-2-Clause",
            "LGPL-2.1-only", "LGPL-2.1-or-later", "LGPL-3.0-only",
            "EPL-2.0", "EPL-1.0",
            "GPL-2.0-only", "GPL-2.0-or-later", "GPL-3.0-only",
            "GPL-3.0-or-later", "CDDL-1.1", "MPL-2.0", "ISC", "Unlicense",
            "0BSD");

    /**
     * License-exception ids known to this dependency set: the token after
     * WITH must match one of these — anything else (including digits) is
     * flagged, not laundered.
     */
    public static final Set<String> KNOWN_SPDX_EXCEPTIONS = Set.of(
            "Classpath-exception-2.0");

    private static final Set<String> OPERATORS = Set.of("AND", "OR", "WITH");
    private static final Set<String> CHAIN_OPERATORS = Set.of("AND", "OR");

    /**
     * Real BOM expressions nest at most 2-3 groups; anything deeper is
     * pathological input, rejected so the check fails typed (flagged row)
     * instead of exhausting the stack.
     */
    private static final int MAX_NESTING = 64;

    private static final Pattern EMPTY_GROUP = Pattern.compile("\\(\\s*\\)");

    private SpdxExpressions() {
    }

    /** Renders the expression with its validity marker. */
    public static String display(String expression) {
        List<String> tokens = tokenize(expression);
        boolean unknown = hasUnknownToken(tokens);
        if (unknown || !validParens(expression)) {
            return expression + " (name not SPDX-normalized)";
        }
        if (!validSpdxExpression(tokens)) {
            return expression + " (not a valid SPDX expression)";
        }
        return expression + " (SPDX expression)";
    }

    /** Tokens with parentheses preserved as their own tokens. */
    static List<String> tokenize(String expression) {
        String spaced = expression.replace("(", " ( ").replace(")", " ) ");
        List<String> tokens = new ArrayList<>();
        for (String token : spaced.trim().split("\\s+")) {
            if (!token.isEmpty()) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    /**
     * Every non-operator token must be a known SPDX id — except the token
     * immediately after WITH, which must be a known SPDX exception id
     * (never an arbitrary number).
     */
    private static boolean hasUnknownToken(List<String> tokens) {
        for (int index = 0; index < tokens.size(); index++) {
            String token = tokens.get(index);
            if (OPERATORS.contains(token) || token.equals("(") || token.equals(")")) {
                continue;
            }
            String previous = index > 0 ? tokens.get(index - 1) : null;
            if ("WITH".equals(previous)) {
                if (!KNOWN_SPDX_EXCEPTIONS.contains(token)) {
                    return true;
                }
            } else if (!KNOWN_SPDX_IDS.contains(token)) {
                return true;
            }
        }
        return false;
    }

    /** Balanced, non-empty parentheses (no "()" groups). */
    private static boolean validParens(String expression) {
        int depth = 0;
        for (int index = 0; index < expression.length(); index++) {
            char character = expression.charAt(index);
            if (character == '(') {
                depth++;
            } else if (character == ')') {
                depth--;
            }
            if (depth < 0) {
                return false;
            }
        }
        return depth == 0 && !EMPTY_GROUP.matcher(expression).find();
    }

    /**
     * Paren-aware SPDX grammar (recursive descent). An operand is a
     * parenthesized group (which must contain a COMPLETE expression — a
     * group never opens with an operator and never directly follows an
     * operand) or a license id optionally followed by WITH and its
     * exception argument. An unparenthesized compound chain uses ONE
     * operator type (SPDX ABNF): "A OR B AND C" must be parenthesized to
     * be valid. All tokens must be consumed.
     */
    static boolean validSpdxExpression(List<String> tokens) {
        return parseOperand(tokens, 0, 0) == tokens.size();
    }

    /** Parses one unit plus its single-operator chain; -1 on any error. */
    private static int parseOperand(List<String> tokens, int position, int depth) {
        position = parseUnit(tokens, position, depth);
        if (position == -1) {
            return -1;
        }
        if (position < tokens.size() && CHAIN_OPERATORS.contains(tokens.get(position))) {
            String operator = tokens.get(position);
            while (position < tokens.size() && tokens.get(position).equals(operator)) {
                position = parseUnit(tokens, position + 1, depth);
                if (position == -1) {
                    return -1;
                }
            }
        }
        return position;
    }

    /**
     * Parses one operand with NO trailing chain: a parenthesized group
     * (itself a complete expression) or a license id optionally followed
     * by WITH and its exception argument.
     */
    private static int parseUnit(List<String> tokens, int position, int depth) {
        if (position >= tokens.size() || depth > MAX_NESTING) {
            return -1;
        }
        String token = tokens.get(position);
        if (token.equals("(")) {
            int inner = parseOperand(tokens, position + 1, depth + 1);
            if (inner == -1 || inner >= tokens.size() || !tokens.get(inner).equals(")")) {
                return -1;
            }
            return inner + 1;
        }
        if (OPERATORS.contains(token) || token.equals(")")) {
            return -1;
        }
        position++;
        if (position < tokens.size() && tokens.get(position).equals("WITH")) {
            position++;
            if (position >= tokens.size() || OPERATORS.contains(tokens.get(position))
                    || tokens.get(position).equals("(") || tokens.get(position).equals(")")) {
                return -1;
            }
            position++;
        }
        return position;
    }
}
