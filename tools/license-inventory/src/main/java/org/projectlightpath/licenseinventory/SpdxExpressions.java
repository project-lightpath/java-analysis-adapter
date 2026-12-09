package org.projectlightpath.licenseinventory;

import java.util.Set;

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

    private SpdxExpressions() {
    }

    /** RED_203 compile stub: behavior arrives in GREEN_203. */
    public static String display(String expression) {
        return expression;
    }
}
