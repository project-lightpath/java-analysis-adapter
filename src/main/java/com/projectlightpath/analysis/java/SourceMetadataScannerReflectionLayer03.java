package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerReflectionLayer03 extends SourceMetadataScannerReflectionLayer02 {

  SourceMetadataScannerReflectionLayer03(AnalysisContext context) {
    super(context);
  }



  // #280 R15 T7 (4935586449): BOTH declaration arms carry the
  // per-segment LINEAR annotation arm — the ReflectionLayer02
  // FIELD_START corruption class (probed: a spaced qualified
  // annotation's greedy give-back put the type capture inside the
  // first segment, captured type `a'); one form, all three
  // declaration patterns (the transposed-copy rule).
  private static final Pattern SHARED_DECLARATION = Pattern.compile(
      "(?m)(?:^|[;{}:])\\s*"
          + "(?:(?:final|volatile|transient)\\s+"
          + "|@" + SourceMetadataScannerTextLayer09.ANNOTATION_QUALIFIED_NAME + "(?:\\s*\\([^;]*\\))?\\s*)*"
          + "([A-Za-z_$][\\w$.]*(?:\\s*<[^;=(){}]+>)?(?:\\s*\\[\\])*)\\s+");
  private static final Pattern BASIC_FOR_SHARED_DECLARATION = Pattern.compile(
      "(?m)\\bfor\\s*\\(\\s*"
          + "(?:(?:final|volatile|transient)\\s+"
          + "|@" + SourceMetadataScannerTextLayer09.ANNOTATION_QUALIFIED_NAME + "(?:\\s*\\([^;]*\\))?\\s*)*"
          + "([A-Za-z_$][\\w$.]*(?:\\s*<[^;=(){}]+>)?(?:\\s*\\[\\])*)\\s+");

  static Optional<LocalDeclaration> sharedLocalDeclaration(
      SourceFile file, String source, MethodInfo owner, String variable, int offset) {
    LocalDeclaration selected = null;
    for (Pattern pattern : List.of(SHARED_DECLARATION, BASIC_FOR_SHARED_DECLARATION)) {
      Matcher matcher = pattern.matcher(source);
      matcher.region(owner.start(), Math.min(offset, source.length()));
      while (matcher.find()) {
        selected = sharedDeclarationMatch(
            file, source, matcher, variable, offset, owner.start(), selected);
      }
    }
    return Optional.ofNullable(selected);
  }

  private final Map<String, Optional<FieldReference>> visibleFields = new HashMap<>();

  FieldReference visibleField(
      SourceFile file, String variable, int siteOffset, String selectedOwner) {
    String siteType = typeContaining(file, siteOffset);
    String key = siteType + '\u0000' + variable + '\u0000' + selectedOwner;
    synchronized (visibleFields) {
      Optional<FieldReference> cached = visibleFields.get(key);
      if (cached != null) {
        return cached.orElse(null);
      }
    }
    FieldReference value = resolveVisibleField(file, variable, siteType, selectedOwner);
    synchronized (visibleFields) {
      Optional<FieldReference> previous =
          visibleFields.putIfAbsent(key, Optional.ofNullable(value));
      return (previous != null ? previous : Optional.ofNullable(value)).orElse(null);
    }
  }

  /** Resolves the nearest visible field for one site type; per-scanner memo target. */
  private FieldReference resolveVisibleField(
      SourceFile file, String variable, String siteType, String selectedOwner) {
    Map<String, Integer> visibleOwners = selectedOwner == null
        ? visibleFieldOwners(file, siteType)
        : selectedOwnerFieldOwners(selectedOwner);
    FieldReference selected = null;
    int selectedDistance = Integer.MAX_VALUE;
    for (SourceFile candidate : files()) {
      Optional<VisibleField> visible = visibleFieldInCandidate(
          candidate, file, variable, siteType, visibleOwners);
      if (visible.isPresent() && visible.get().distance() < selectedDistance) {
        selectedDistance = visible.get().distance();
        selected = visible.get().reference();
      }
    }
    return selected;
  }

  Optional<LocalDeclaration> activeLocalDeclaration(
      SourceFile file, MethodInfo owner, String variable, int offset) {
    String source = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    Optional<LocalDeclaration> simple = simpleLocalDeclaration(source, owner, variable, offset);
    Optional<LocalDeclaration> shared =
        sharedLocalDeclaration(file, source, owner, variable, offset);
    return shared.isPresent() ? shared : simple;
  }

  FieldReference visibleField(SourceFile file, String variable, int siteOffset) {
    return visibleField(file, variable, siteOffset, null);
  }

  boolean hasVisibleValueNamed(SourceFile file, String variable, int offset) {
    MethodInfo owner = methodContaining(file, offset);
    return (!owner.name().equals("<unknown>") && hasParameter(owner, variable))
        || (!owner.name().equals("<unknown>")
            && activeLocalDeclaration(file, owner, variable, offset).isPresent())
        || visibleField(file, variable, offset) != null;
  }

  boolean hasVisibleField(
      SourceFile file, String type, String variable, int siteOffset, String selectedOwner) {
    FieldReference visibleField = visibleField(file, variable, siteOffset, selectedOwner);
    return visibleField != null
        && isJdkDeclaredType(
            visibleField.file(), visibleField.type(), visibleField.offset(), type);
  }

  boolean hasVisibleField(SourceFile file, String type, String variable, int siteOffset) {
    return hasVisibleField(file, type, variable, siteOffset, null);
  }
}
