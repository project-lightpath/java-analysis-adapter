package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Issue #87, dependency arm: provider eligibility read from the provider's
 * CLASS FILE. The class file materializes every implicit constructor, so
 * this arm needs no implicitness reasoning: eligibility is exactly a public
 * class with a public {@code <init>()V} that is not an interface, abstract,
 * or a non-static member class.
 *
 * <p>A provider that cannot be located on the analyzed classpath is
 * {@code ABSENT} and one that cannot be read is {@code UNKNOWN} — both
 * evidence-only, never a downgrade: the analyzed classpath is provably
 * partial by design (selected resource trees, WAR-contained and
 * MR-JAR-versioned providers are invisible to a plain name lookup).
 */
final class ServiceLoaderProviderClassfile {
  private ServiceLoaderProviderClassfile() {}

  static ServiceLoaderProviderEligibility.Eligibility eligibility(
      AnalysisContext context, String provider) {
    List<Path> entries = searchableEntries(context);
    if (entries.isEmpty()) {
      return ServiceLoaderProviderEligibility.unknown("classpath_unavailable");
    }
    String entryName = provider.replace('.', '/') + ".class";
    boolean entryFailedToRead = false;
    for (Path entry : entries) {
      try {
        byte[] bytes = readEntry(entry, entryName);
        if (bytes == null) {
          continue;
        }
        return parsedEligibility(bytes);
      } catch (java.io.IOException error) {
        // An entry that exists but cannot be read is OUR limitation, not
        // the provider's absence (implementation-review round 1): the
        // provider may live in the unreadable archive.
        entryFailedToRead = true;
      }
    }
    if (entryFailedToRead) {
      return ServiceLoaderProviderEligibility.unknown("dependency_unreadable");
    }
    return new ServiceLoaderProviderEligibility.Eligibility(
        ServiceLoaderProviderEligibility.Eligibility.ABSENT,
        "provider_not_found", "classfile");
  }

  /**
   * Parses one provider class file, degrading an unparseable byte stream to
   * UNKNOWN (our limitation, not the program's). ASM's reader rejects a bad
   * magic number or truncated stream with these runtime exceptions.
   */
  private static ServiceLoaderProviderEligibility.Eligibility parsedEligibility(byte[] bytes) {
    try {
      return fromClassfile(bytes);
    } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException error) {
      return ServiceLoaderProviderEligibility.unknown("dependency_unreadable");
    }
  }

  private static List<Path> searchableEntries(AnalysisContext context) {
    List<Path> entries = new ArrayList<>();
    Path applicationClasses = context.applicationClasses();
    if (applicationClasses != null && Files.isDirectory(applicationClasses)) {
      entries.add(applicationClasses);
    }
    for (Path path : context.dependencyClasspath()) {
      if (path != null && Files.exists(path)) {
        entries.add(path);
      }
    }
    return List.copyOf(entries);
  }

  private static byte[] readEntry(Path entry, String entryName) throws IOException {
    if (Files.isDirectory(entry)) {
      Path file = entry.resolve(entryName);
      return Files.isRegularFile(file) ? Files.readAllBytes(file) : null;
    }
    return zipEntry(entry, entryName);
  }

  private static byte[] zipEntry(Path archive, String entryName) throws IOException {
    try (ZipFile zip = new ZipFile(archive.toFile())) {
      ZipEntry zipEntry = zip.getEntry(entryName);
      if (zipEntry == null) {
        return null;
      }
      return zip.getInputStream(zipEntry).readAllBytes();
    }
  }

  /**
   * The classfile test: the class file materializes implicit constructors,
   * so eligibility is exactly the access-flag and {@code <init>()V} check.
   */
  static ServiceLoaderProviderEligibility.Eligibility fromClassfile(byte[] bytes) {
    boolean[] publicNoArgConstructor = {false};
    boolean[] nonStaticMember = {false};
    ClassReader reader = new ClassReader(bytes);
    try {
      reader.accept(new ClassVisitor(Opcodes.ASM9) {
        @Override
        public void visit(int version, int access, String name, String signature,
            String superName, String[] interfaces) {
          if ((access & Opcodes.ACC_INTERFACE) != 0) {
            throw new IneligibleSignal("interface_provider");
          }
          if ((access & Opcodes.ACC_ABSTRACT) != 0) {
            throw new IneligibleSignal("abstract_provider");
          }
          if ((access & Opcodes.ACC_PUBLIC) == 0) {
            throw new IneligibleSignal("class_not_accessible");
          }
        }

        @Override
        public MethodVisitor visitMethod(
            int access, String name, String descriptor, String signature, String[] exceptions) {
          if ("<init>".equals(name) && "()V".equals(descriptor)
              && (access & Opcodes.ACC_PUBLIC) != 0) {
            publicNoArgConstructor[0] = true;
          }
          return null;
        }

        @Override
        public void visitInnerClass(String name, String outerName, String innerName,
            int access) {
          // Only the provider's OWN entry counts: the attribute lists every
          // referenced inner class too.
          if (name != null && name.equals(reader.getClassName())
              && (access & Opcodes.ACC_STATIC) == 0
              && outerName != null) {
            nonStaticMember[0] = true;
          }
        }
      }, ClassReader.SKIP_CODE | ClassReader.SKIP_FRAMES);
    } catch (IneligibleSignal signal) {
      return ServiceLoaderProviderEligibility.ineligible(signal.getMessage());
    }
    if (nonStaticMember[0]) {
      return ServiceLoaderProviderEligibility.ineligible("non_static_inner_provider");
    }
    return publicNoArgConstructor[0]
        ? new ServiceLoaderProviderEligibility.Eligibility(
            ServiceLoaderProviderEligibility.Eligibility.ELIGIBLE, null, "classfile")
        : ServiceLoaderProviderEligibility.ineligible("no_accessible_noarg_ctor");
  }

  /** Signals an early ineligible verdict through the ASM visitor. */
  private static final class IneligibleSignal extends RuntimeException {
    IneligibleSignal(String reason) {
      super(reason, null, false, false);
    }
  }
}
