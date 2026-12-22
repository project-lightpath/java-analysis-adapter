package org.springframework.beans.factory;

/** Test-lane stub at the canonical Spring FQN (Spring 5.3.31
 * ObjectProvider: {@code ObjectProvider<T> extends ObjectFactory<T>});
 * RUNTIME retention by way of being an interface the fixture classes
 * implement. Added additively at S3 (issue #373): the h97c cell's fixture
 * sources reference the FQN, and the binding pass's shape guard excludes
 * it by FQCN (an application's own demo.Provider-like type stays
 * eligible). */
public interface ObjectProvider<T> extends ObjectFactory<T> {
}
