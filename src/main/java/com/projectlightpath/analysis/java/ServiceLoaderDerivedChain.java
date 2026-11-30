package com.projectlightpath.analysis.java;

/**
 * Issue #88 RED stub: the multi-statement derived-chain correlation is not
 * implemented yet; every shape abstains.
 */
final class ServiceLoaderDerivedChain {
  private ServiceLoaderDerivedChain() {}

  static boolean invokeIsBoundThroughLocal(
      String sourceText,
      ServiceLoaderCallSite site,
      String targetMethod,
      int targetLine,
      String targetReceiver) {
    return false;
  }
}
