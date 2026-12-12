package com.projectlightpath.analysis.java;

/**
 * The owned c14n11-v1 XML canonicalizer (#244, PLAN-244 D1): the byte rules
 * of the deleted Go reference, ported over a secure DOM parse, plus the
 * fail-closed raw-lexical guard for the constructs a conforming DOM cannot
 * represent faithfully (literal TAB/CR/LF inside attribute values, BOM,
 * non-UTF-8 encoding declarations, duplicate rendered attribute names).
 */
final class XmlC14n {

  private XmlC14n() {}

  /** Canonicalize well-formed XML text; every rejection is coded. */
  static byte[] canonicalize(String xml) {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
