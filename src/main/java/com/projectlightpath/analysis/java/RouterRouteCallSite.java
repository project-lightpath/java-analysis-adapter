package com.projectlightpath.analysis.java;

import java.nio.file.Path;

/**
 * One javac-bound RouterFunctions.route registration site (#267): the
 * call site plus the method-referenced handler member it binds. The
 * handler's source file is guaranteed SELECTED (the provenance rule:
 * a class-file-origin handler declines — no source anchor exists for
 * the {@code handler_method} evidence).
 *
 * <p>CR-M3 (CodeRabbit round 1): {@code handlerSignature} is the BOUND
 * signature — the erased parameter types joined with {@code ;} — which
 * distinguishes overloaded handler methods sharing one
 * {@code binaryName#name}; the fact grouping and fact id consume it,
 * the DISPLAY callee keeps {@code binaryName#name}.
 */
record RouterRouteCallSite(
    Path file,
    int line,
    String spelling,
    String handlerMember,
    String handlerSignature,
    Path handlerSourceFile,
    int handlerLine,
    String receiverFqn) {}
