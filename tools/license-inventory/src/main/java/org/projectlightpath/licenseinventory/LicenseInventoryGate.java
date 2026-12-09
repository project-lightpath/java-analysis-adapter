package org.projectlightpath.licenseinventory;

import java.util.ArrayList;
import java.util.List;

/**
 * CLI entry point of the license inventory gate (#203).
 *
 * <pre>
 *   java -jar license-inventory-gate.jar BOM... [--annotations FILE]
 *        (--check FILE | --write FILE)
 * </pre>
 *
 * <p>Exit codes: 0 success, 1 fail-closed gate condition (drift, missing
 * license data, unparsable input), 2 usage error ({@code --check} and
 * {@code --write} are mutually exclusive; at least one BOM is required).
 */
public final class LicenseInventoryGate {

    private LicenseInventoryGate() {
    }

    /** Runs the gate; returns the process exit code. Diagnostics go to stderr. */
    public static int run(String[] args) {
        // RED_203 compile stub: behavior arrives in GREEN_203.
        List<String> boms = new ArrayList<>();
        for (String arg : args) {
            if (!arg.startsWith("--")) {
                boms.add(arg);
            }
        }
        return boms.isEmpty() ? 2 : 0;
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }
}
