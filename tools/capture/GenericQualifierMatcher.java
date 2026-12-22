import java.lang.reflect.Type;

/**
 * The Rule E seam (issue #373, S3 of the #308 rebuild): the generics-as-
 * qualifiers verification {@code BindingScanner.emitBinding} calls before
 * attributing a binding. Spring 5.3 resolves injection points against the
 * FULL parameterized type — generic arguments act as autowiring
 * qualifiers — and the erased type-match cannot see any of it, so
 * compatibility must be ESTABLISHED before a binding row is emitted;
 * abstention is the safe direction.
 *
 * <p>INTERIM semantics at the S3 boundary (the issue body's receipt): a
 * raw/erased {@code Class} member reads TRUE — S3's emitting cells bind
 * raw-type members — and a PARAMETERIZED member reads FALSE (its
 * compatibility cannot be established without the matcher). The
 * parameterized-abstaining half is PROVISIONAL and replaced by S4-PR1,
 * whose acceptance MUST re-run the S3 lane and must fail if any provider
 * FQCN guard is removed (the h97/h97b/h97c cells' discriminating
 * environment).
 *
 * <p>Ownership (issue #373): {@code BindingScanner} calls this seam but
 * owns nothing inside it; S4 owns the body. S4's implementation resolves
 * the bound bean's generic identity through
 * {@code CandidateScanner.factoryMethodGenericReturnType} and the
 * {@code AMBIGUOUS_FACTORY_RETURN} marker BY IMPORT (package-private,
 * widened at S3) — never a second factory-return resolver.
 *
 * <p>Reflection-only and Java-8 compatible: compiles against the TARGET
 * application's toolchain with no Spring classes on the compile classpath.
 */
final class GenericQualifierMatcher {

  private GenericQualifierMatcher() {}

  /**
   * True when the bound bean's generic instantiation of the declared
   * member type is compatible. INTERIM body: raw/erased {@link Class}
   * members are accepted; {@link java.lang.reflect.ParameterizedType}
   * members are ABSTAINED (never established — the safe direction).
   * The BARE type-variable member abstention is a member-shape rule in
   * {@code BindingScanner.emitBinding}, NOT here — S4's replacement must
   * not be able to drop it.
   */
  static boolean compatible(Object factory, String bound,
      Object boundMergedDefinition, Type declaredGenericType) {
    return declaredGenericType instanceof Class;
  }
}
