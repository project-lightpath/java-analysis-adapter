package org.projectlightpath.licenseinventory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
 * The repo file is never written by the check path: update it deliberately
 * with {@code make license-inventory-write} after dependency changes.
 */
public final class LicenseInventoryGate {

    private LicenseInventoryGate() {
    }

    /** Runs the gate; returns the process exit code. Diagnostics go to stderr. */
    public static int run(String[] args) {
        List<Path> boms = new ArrayList<>();
        Path annotations = null;
        Path check = null;
        Path write = null;
        for (int index = 0; index < args.length; index++) {
            String arg = args[index];
            try {
                switch (arg) {
                    case "--annotations" -> annotations = Path.of(args[++index]);
                    case "--check" -> check = Path.of(args[++index]);
                    case "--write" -> write = Path.of(args[++index]);
                    default -> {
                        if (arg.startsWith("--")) {
                            return usage("unknown option: " + arg);
                        }
                        boms.add(Path.of(arg));
                    }
                }
            } catch (ArrayIndexOutOfBoundsException error) {
                return usage("missing value for " + arg);
            }
        }
        if (boms.isEmpty()) {
            return usage("at least one BOM is required");
        }
        if (check != null && write != null) {
            return usage("--check and --write are mutually exclusive");
        }
        String rendered;
        try {
            InventoryRenderer.validateInventory(boms, annotations);
            rendered = InventoryRenderer.renderInventory(boms, annotations);
        } catch (InventoryRenderer.InventoryError error) {
            System.err.println("license inventory: " + error.getMessage());
            return 1;
        }
        if (check != null) {
            String committed;
            try {
                committed = Files.readString(check, StandardCharsets.UTF_8);
            } catch (IOException error) {
                System.err.println("license inventory: cannot read committed inventory "
                        + check + ": " + error + "; run `make license-inventory-write` "
                        + "to generate it");
                return 1;
            }
            if (!Files.isRegularFile(check) || !committed.equals(rendered)) {
                System.err.println("license inventory: " + check + " is missing or drifted "
                        + "from the SBOMs; run `make license-inventory-write` and commit "
                        + "the result");
                return 1;
            }
            System.out.println("license inventory: " + check + " is current");
            return 0;
        }
        if (write != null) {
            try {
                Files.writeString(write, rendered, StandardCharsets.UTF_8);
            } catch (IOException error) {
                System.err.println("license inventory: cannot write " + write + ": " + error);
                return 1;
            }
            System.out.println("license inventory: wrote " + write);
            return 0;
        }
        System.out.print(rendered);
        return 0;
    }

    private static int usage(String message) {
        System.err.println("usage: license-inventory-gate BOM... [--annotations FILE]"
                + " (--check FILE | --write FILE): " + message);
        return 2;
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }
}
