package org.springframework.beans.factory.support;

/**
 * Test-lane stub of Spring 5.3.31's PACKAGE-PRIVATE NullBean sentinel
 * (spring-beans/src/main/java/org/springframework/beans/factory/support/
 * NullBean.java — verified package): a FactoryBean whose getObject()
 * returns null caches a NullBean as the product while type lookup keeps
 * returning the advertised type. The real class exposes no public
 * surface — detection is by CLASS NAME only — so the stub lives at
 * Spring's exact FQN and stays package-private like the original.
 */
class NullBean {}
