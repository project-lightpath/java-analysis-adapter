package org.springframework.beans.factory;

/**
 * Test-lane stub of Spring's PACKAGE-PRIVATE NullBean sentinel (PR-315
 * review, H29f): a FactoryBean whose getObject() returns null caches a
 * NullBean as the product while type lookup keeps returning the
 * advertised type. The harness detects the sentinel by CLASS NAME (the
 * real class exposes no public surface), so the stub lives at Spring's
 * exact FQN and stays package-private like the original.
 */
class NullBean {}
