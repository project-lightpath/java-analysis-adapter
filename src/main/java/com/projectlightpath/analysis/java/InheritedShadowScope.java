package com.projectlightpath.analysis.java;

/**
 * The inherited member-type shadow's site scope (#301, PLAN-301 D5): which
 * inherited-namesake test the shared annotation-admit decision consults.
 *
 * <p>BODY: the occurrence's owner has its OWN single-level inherited
 * members in scope (method parameter lists, method annotation blocks —
 * JLS 6.3: inherited member types are in scope throughout the entire
 * body of the class, including method headers), so the admit decision
 * consults {@code inheritedMemberTypeShadowsImportIncludingSelf}.
 *
 * <p>HEADER: the occurrence site is a class header (class-annotation
 * block, class-level co-annotation) — the type's OWN superclass is being
 * named or not yet in scope there (the recorded #159 P2.15 round-2 javac
 * ruling, JDK-4901280), so only the ENCLOSING-CHAIN variant
 * {@code inheritedMemberTypeShadowsImport} applies. The {@code
 * ArcVetoScanning} header site deliberately keeps this arm (the
 * "#226-legacy defect, boundary-ruled to #243" — this issue family):
 * blanking a header spelling javac binds to the import would silently
 * drop a veto and FABRICATE a bean, the primary bug class.
 */
enum InheritedShadowScope {
  BODY, HEADER
}
