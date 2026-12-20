package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Issue #317 — the T-2 tier of the #264 from-scratch decomposition
 * (PLAN-317): the TRI-STATE lookup machinery of the binary universe
 * (FOUND / UNREADABLE / ABSENT, the CR-…197 class), split from
 * {@link WildcardBindingUniverse} at the PMD GodClass threshold (the
 * {@code InheritedSuperclassResolution} split precedent; behavior
 * identical, the placement documented in the refactor commit
 * message).
 *
 * <p>The lookup discipline (probed, PLAN-317 §4): confirmed absence
 * requires {@code notExists} — {@code exists()} false AND
 * {@code notExists()} false is an UNDETERMINABLE probe, the lookup
 * FAILURE (R18-12/R19-3), at the entry (before the ancestor walk
 * runs), at every level of the child ancestor walk, and at the child
 * probe itself. The nearest-existing-ancestor decides a missing
 * entry (R13): the first ancestor whose {@code exists()} is true
 * answers readable-AND-executable ⇒ ABSENT, else UNREADABLE. The
 * archive contract is FORMAT-based, never extension-based (R10-11):
 * any readable zip-format archive — a {@code .zip} exactly like a
 * {@code .jar} — is consulted through {@link ZipFile}; a non-archive
 * file fails the open ⇒ UNREADABLE; a zip DIRECTORY entry named like
 * the classfile is the lookup FAILURE, never a fabricated FOUND
 * (probed: getEntry falls back to the directory entry — the
 * filesystem branch's directory parity).
 *
 * <p>The PERMISSION-GATED branches (an unreadable or unsearchable
 * directory) are effective only under an unprivileged user: the
 * acceptance cells carry the privileged-user assumption through the
 * root-skip discipline, and their deterministic twins (the
 * symlink-loop and corrupt-jar shapes) fire under any user. The
 * reference's
 * {@code catch (AccessControlException | UnsupportedOperationException)}
 * guards are deliberately not rebuilt: the manifestation set is
 * empty on this harness (no SecurityManager anywhere in the suite;
 * the probes throw plain POSIX exceptions the existing contains
 * already absorb).
 *
 * <p>KNOWN ARCHIVE BLINDNESS, registered on the parent #264 (both
 * degrade safely to abstention at T-2 and become false-PROVEN inputs
 * at rung 8's baseline, T-6 #321): plain {@code ZipFile.getEntry} does not
 * see {@code META-INF/versions/N/...} entries (the MR-jar residual)
 * and does not find entries stored with a leading slash
 * ({@code /demo/Path.class} — probed). The legacy
 * {@code SourceMetadataScannerConfigurationLayer.dependencyContains}
 * sibling divergence is receipted on {@link WildcardBindingUniverse}.
 */
final class WildcardBinaryLookup {

  /** The tri-state outcome of one binary lookup (CR-…197). */
  enum BinaryLookup { FOUND, ABSENT, UNREADABLE }

  /**
   * The tri-state lookup of one relative classfile on one declared
   * binary entry (CR-…197), coordinating three fail-closed steps.
   */
  static BinaryLookup binaryEntryState(Path entry, String relative) {
    if (!Files.exists(entry)) {
      // R19-3: the entry-level discrimination runs FIRST — an
      // undeterminable entry probe is the lookup FAILURE, never a
      // confirmed absence (a searchable parent cannot rescue it).
      if (!Files.notExists(entry)) {
        return BinaryLookup.UNREADABLE;
      }
      return missingEntryState(entry);
    }
    if (Files.isDirectory(entry)) {
      return directoryEntryState(entry, relative);
    }
    return archiveEntryState(entry, relative);
  }

  /**
   * The R13 arm: a CONFIRMED-missing entry decided by the NEAREST
   * EXISTING ANCESTOR — the first ancestor whose exists() is true
   * answers readable+executable ⇒ ABSENT, else UNREADABLE (an
   * unsearchable ancestor at ANY depth makes the missing entry
   * unprovable — its children cannot be stat'd); a fully traversable
   * chain is the confirmed ABSENCE.
   */
  private static BinaryLookup missingEntryState(Path entry) {
    Path ancestor = entry.getParent();
    while (ancestor != null) {
      if (Files.exists(ancestor)) {
        return Files.isReadable(ancestor) && Files.isExecutable(ancestor)
            ? BinaryLookup.ABSENT : BinaryLookup.UNREADABLE;
      }
      if (!Files.notExists(ancestor)) {
        // Race-only arm (impl-review round-1 NIT): reaching the walk
        // requires notExists(entry) — every ancestor on the chain
        // was determinable — so this fires only under a mid-probe
        // filesystem race; fail-closed.
        return BinaryLookup.UNREADABLE;
      }
      ancestor = ancestor.getParent();
    }
    return BinaryLookup.ABSENT;
  }

  /**
   * The child lookup on an existing DIRECTORY entry: the
   * PARENT-AWARE ancestor walk first, then the child probe (a
   * regular file ⇒ FOUND; confirmed-missing ⇒ ABSENT; anything else
   ⇒ the FAILURE).
   */
  private static BinaryLookup directoryEntryState(
      Path entry, String relative) {
    Path child = entry.resolve(relative);
    BinaryLookup walked = binaryAncestorWalk(entry, child);
    if (walked != null) {
      return walked;
    }
    if (Files.isRegularFile(child)) {
      return BinaryLookup.FOUND;
    }
    return Files.notExists(child) ? BinaryLookup.ABSENT
        : BinaryLookup.UNREADABLE;
  }

  /**
   * R10-11: the archive contract is FORMAT-based, never
   * extension-based — a readable .zip is consulted exactly like a
   * .jar; a non-archive file fails the open ⇒ UNREADABLE. A zip
   * DIRECTORY entry named like the classfile ({@code
   * demo/Path.class/}) is NOT a classfile (probed: getEntry falls
   * back to the directory entry, which would fabricate a FOUND ⇒
   * SHADOWED without the isDirectory check — the fresh-eyes round-1
   * MAJOR).
   */
  private static BinaryLookup archiveEntryState(Path entry,
      String relative) {
    try (ZipFile archive = new ZipFile(entry.toFile())) {
      ZipEntry zipEntry = archive.getEntry(relative);
      if (zipEntry == null) {
        return BinaryLookup.ABSENT;
      }
      return zipEntry.isDirectory() ? BinaryLookup.UNREADABLE
          : BinaryLookup.FOUND;
    } catch (IOException error) {
      return BinaryLookup.UNREADABLE;
    }
  }

  /**
   * The child-chain walk for an existing DIRECTORY entry (R2-9 /
   * R7-16 / R10-10): the entry's own searchability gates every child
   * lookup — a readable-but-unsearchable root makes exists() fail
   * closed for EXISTING children, which is the lookup FAILURE, never
   * an absence. The walk decides BOTTOM-UP and only at a level whose
   * PARENT is traversable (readable+executable) — only then is
   * exists() authoritative; an existing-but-unreachable level is
   * UNREADABLE, a confirmed-missing level under a traversable parent
   * is ABSENT. NULL when the chain is clear (the caller probes the
   * child itself). The caller has verified the entry EXISTS and is a
   * directory; an unreadable or unsearchable root is always the
   * FAILURE (fail-closed under a mid-probe deletion race too — the
   * fresh-eyes round-1 NIT: a race-blind ABSENT here would fabricate
   * a confirmed absence).
   */
  private static BinaryLookup binaryAncestorWalk(Path entry,
      Path child) {
    if (!Files.isReadable(entry) || !Files.isExecutable(entry)) {
      return BinaryLookup.UNREADABLE;
    }
    for (Path level = child; level != null && !level.equals(entry);
        level = level.getParent()) {
      if (Files.isReadable(level)) {
        continue;
      }
      Path parent = level.getParent();
      if (parent != null
          && !(Files.isReadable(parent) && Files.isExecutable(parent))) {
        // The level is unreachable THROUGH its parent — the parent
        // level's own probe decides.
        continue;
      }
      // R18-12: confirmed absence requires notExists — exists()
      // false AND notExists() false is an undeterminable probe.
      if (!Files.exists(level) && Files.notExists(level)) {
        return BinaryLookup.ABSENT;
      }
      return BinaryLookup.UNREADABLE;
    }
    return null;
  }

  /**
   * True when one declared binary entry is READABLE and ENUMERABLE
   * (the health-gate probe, R10-10 — it MATCHES the walk's own
   * discrimination): an existing directory must be readable AND
   * searchable (executable); an archive must open; an entry whose
   * probe is undeterminable is NOT enumerable (matching the lookup's
   * UNREADABLE — the gate must never claim a universe it cannot
   * see). An ABSENT entry is declared-absent (enumerable — §1a).
   */
  static boolean binaryEntryEnumerable(Path entry) {
    if (!Files.exists(entry)) {
      return Files.notExists(entry);
    }
    if (Files.isDirectory(entry)) {
      return Files.isReadable(entry) && Files.isExecutable(entry);
    }
    return jarReadable(entry);
  }

  /** The archive-open probe shared by the gate and the walk. */
  private static boolean jarReadable(Path entry) {
    try (ZipFile archive = new ZipFile(entry.toFile())) {
      return archive.size() >= 0;
    } catch (IOException error) {
      return false;
    }
  }

  private WildcardBinaryLookup() {}
}
