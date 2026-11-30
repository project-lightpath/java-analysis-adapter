package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Issue #87: whether a provider named by a ServiceLoader descriptor can
 * actually be instantiated by {@code java.util.ServiceLoader}.
 *
 * <p>The model answers in one of four states. {@code ELIGIBLE}: the provider
 * is proven to be an accessible, concrete class with a public no-arg
 * constructor in the REFLECTION domain (JLS 8.8.9 default-constructor
 * access, 8.9.2 enum-constructor privacy, 8.10.4.2 record-canonical access,
 * 8.10.3 the canonical component vector, 13.1 synthetic members).
 * {@code INELIGIBLE}: the provider is proven NOT instantiable — the only
 * state that downgrades certainty, and never promotes. {@code ABSENT} and
 * {@code UNKNOWN}: the analyzed classpath is provably partial by design
 * (selected resource trees, WAR-contained and MR-JAR-versioned providers),
 * so a provider that cannot be located or read is recorded as evidence
 * without a downgrade — over-abstention is the defect class this issue
 * exists to remove.
 *
 * <p>Source-visible providers resolve through the javac index; dependency
 * providers through their class files (ASM). The class file materializes
 * every implicit constructor, so the classfile arm needs no implicitness
 * reasoning: eligibility there is exactly a public class with a public
 * {@code <init>()V} that is not an interface, abstract, or a non-static
 * member class.
 */
final class ServiceLoaderProviderEligibility {
  private ServiceLoaderProviderEligibility() {}

  record Eligibility(String status, String reason, String basis) {
    static final String ELIGIBLE = "eligible";
    static final String INELIGIBLE = "ineligible";
    static final String ABSENT = "absent";
    static final String UNKNOWN = "unknown";
  }

  record ConstructorShape(String access, List<String> reflectionParameters) {}

  record SourceShape(
      String declarationKind,
      boolean publicType,
      boolean abstractType,
      String nestingKind,
      boolean staticType,
      List<ConstructorShape> constructors) {}

  /**
   * Resolves one provider by binary name. Source arm first (javac index),
   * then the dependency (classfile) arm. Never throws: every unreadable
   * input degrades to UNKNOWN.
   */
  static Eligibility eligibility(AnalysisContext context, String provider) {
    Objects.requireNonNull(context, "analysis context");
    if (provider == null || provider.isBlank()) {
      return unknown("provider_unnamed");
    }
    Eligibility indexed = fromIndexMatches(indexMatches(context, provider));
    if (indexed != null) {
      return indexed;
    }
    return dependencyEligibility(context, provider);
  }

  private static List<JavacSourceSymbolIndex.TypeInfo> indexMatches(
      AnalysisContext context, String provider) {
    if (!JavacSourceSymbolIndex.enabled()) {
      return List.of();
    }
    Optional<JavacSourceSymbolIndex> index = JavacSourceSymbolIndex.of(context);
    return index.map(value -> value.type(provider)).orElse(List.of());
  }

  /**
   * The source arm's selection step: null when the provider is not
   * source-visible (fall through to the classfile arm), UNKNOWN when the
   * index cannot prove the shape.
   */
  static Eligibility fromIndexMatches(List<JavacSourceSymbolIndex.TypeInfo> matches) {
    if (matches == null || matches.isEmpty()) {
      return null;
    }
    if (matches.size() > 1) {
      return unknown("ambiguous_index");
    }
    JavacSourceSymbolIndex.TypeInfo type = matches.get(0);
    if (type.shape().errorType() || type.shape().duplicateBinaryName()) {
      return unknown("ambiguous_index");
    }
    Eligibility source = fromSourceShape(shapeOf(type));
    return new Eligibility(source.status(), source.reason(), "source");
  }

  private static SourceShape shapeOf(JavacSourceSymbolIndex.TypeInfo type) {
    List<ConstructorShape> constructors = new ArrayList<>();
    for (JavacSourceSymbolIndex.MemberInfo member : type.members()) {
      if (!"constructor".equals(member.kind())) {
        continue;
      }
      constructors.add(new ConstructorShape(
          member.access(),
          JavacReflectionConstructors.reflectionParameters(member, type, true)));
    }
    return new SourceShape(
        type.shape().declarationKind(),
        type.shape().publicType(),
        type.shape().abstractType(),
        type.nestingKind(),
        type.shape().staticType(),
        List.copyOf(constructors));
  }

  /** The JLS service-provider constructor test for one source-visible shape. */
  static Eligibility fromSourceShape(SourceShape shape) {
    if ("LOCAL".equals(shape.nestingKind()) || "ANONYMOUS".equals(shape.nestingKind())) {
      // Same fail-closed precedent as JavacReflectionConstructors: a
      // local/anonymous owner's synthetic constructor parameters cannot be
      // derived from the nesting kind.
      return unknown("nesting_unprovable");
    }
    if ("interface".equals(shape.declarationKind())
        || "annotation_type".equals(shape.declarationKind())) {
      return ineligible("interface_provider");
    }
    if ("enum".equals(shape.declarationKind())) {
      return ineligible("enum_provider");
    }
    if (shape.abstractType()) {
      return ineligible("abstract_provider");
    }
    if (!shape.publicType()) {
      // ServiceLoader instantiates classpath providers reflectively from
      // java.util without setAccessible (verified against the JDK's
      // ServiceLoader.getConstructor), so an inaccessible declaring class
      // fails even with a public constructor.
      return ineligible("class_not_accessible");
    }
    if ("MEMBER".equals(shape.nestingKind()) && !shape.staticType()) {
      return ineligible("non_static_inner_provider");
    }
    List<ConstructorShape> zeroArg = new ArrayList<>();
    for (ConstructorShape constructor : shape.constructors()) {
      if (constructor.reflectionParameters().isEmpty()) {
        zeroArg.add(constructor);
      }
    }
    for (ConstructorShape constructor : zeroArg) {
      if ("public".equals(constructor.access())) {
        return eligible();
      }
      if ("package".equals(constructor.access())) {
        // Either the JLS-implicit default constructor of this public class
        // (public by 8.8.9) or an explicit package-private one —
        // index-indistinguishable, and treating it eligible keeps today's
        // behavior (the safe direction).
        return eligible();
      }
    }
    if ("record".equals(shape.declarationKind()) && zeroArg.size() == 1
        && "package".equals(zeroArg.get(0).access())) {
      // The implicit canonical constructor of a zero-component record is
      // public (JLS 8.10.4.2); javac reports it unmodified.
      return eligible();
    }
    return ineligible("no_accessible_noarg_ctor");
  }

  // ---- Dependency (classfile) arm ----

  private static Eligibility dependencyEligibility(
      AnalysisContext context, String provider) {
    List<Path> entries = searchableEntries(context);
    if (entries.isEmpty()) {
      return unknown("classpath_unavailable");
    }
    String entryName = provider.replace('.', '/') + ".class";
    for (Path entry : entries) {
      byte[] bytes = readEntry(entry, entryName);
      if (bytes == null) {
        continue;
      }
      try {
        return fromClassfile(bytes);
      } catch (RuntimeException error) {
        return unknown("dependency_unreadable");
      }
    }
    return new Eligibility(Eligibility.ABSENT, "provider_not_found", "classfile");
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

  private static byte[] readEntry(Path entry, String entryName) {
    try {
      if (Files.isDirectory(entry)) {
        Path file = entry.resolve(entryName);
        return Files.isRegularFile(file) ? Files.readAllBytes(file) : null;
      }
      try (ZipFile zip = new ZipFile(entry.toFile())) {
        ZipEntry zipEntry = zip.getEntry(entryName);
        if (zipEntry == null) {
          return null;
        }
        return zip.getInputStream(zipEntry).readAllBytes();
      }
    } catch (IOException error) {
      return null;
    }
  }

  /**
   * The classfile test: the class file materializes implicit constructors,
   * so eligibility is exactly the access-flag and {@code <init>()V} check.
   */
  static Eligibility fromClassfile(byte[] bytes) {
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
        public org.objectweb.asm.MethodVisitor visitMethod(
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
      return ineligible(signal.getMessage());
    }
    if (nonStaticMember[0]) {
      return ineligible("non_static_inner_provider");
    }
    return publicNoArgConstructor[0]
        ? new Eligibility(Eligibility.ELIGIBLE, null, "classfile")
        : ineligible("no_accessible_noarg_ctor");
  }

  /** Signals an early ineligible verdict through the ASM visitor. */
  private static final class IneligibleSignal extends RuntimeException {
    IneligibleSignal(String reason) {
      super(reason, null, false, false);
    }
  }

  private static Eligibility eligible() {
    return new Eligibility(Eligibility.ELIGIBLE, null, null);
  }

  private static Eligibility ineligible(String reason) {
    return new Eligibility(Eligibility.INELIGIBLE, reason, null);
  }

  private static Eligibility unknown(String reason) {
    return new Eligibility(Eligibility.UNKNOWN, reason, null);
  }
}
