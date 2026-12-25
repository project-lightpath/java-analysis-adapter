package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Issue #317 — the T-2 tier of the #264 decomposition (PLAN-317): the
 * TRI-STATE binary lookup (FOUND / UNREADABLE / ABSENT, CR-…197),
 * split from {@link WildcardBindingUniverse} at the PMD GodClass
 * threshold (behavior identical).
 *
 * <p>Contract (probed, PLAN-317 §4): confirmed absence requires
 * {@code notExists} — an undeterminable probe is the FAILURE at the
 * entry, every walk level, and the child probe; the nearest-existing
 * ancestor decides a missing entry; the archive contract is
 * FORMAT-based (R10-11) and a zip DIRECTORY entry is the FAILURE,
 * never a FOUND. Permission-gated branches, the SecurityManager
 * non-rebuild, and the MR-jar/leading-slash blindness: PLAN-317 / #264.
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
   * .jar; a failed open ⇒ UNREADABLE. A zip DIRECTORY entry named
   * like the classfile is NOT a classfile (probed; the isDirectory
   * check prevents a fabricated FOUND — fresh-eyes round-1 MAJOR).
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
   * lookup; the walk decides BOTTOM-UP, only at a level whose PARENT
   * is traversable — confirmed-missing ⇒ ABSENT, existing-but-
   * unreachable ⇒ UNREADABLE. NULL when the chain is clear;
   * fail-closed under a mid-probe deletion race.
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
