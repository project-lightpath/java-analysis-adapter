package com.projectlightpath.analysis.java;

import java.nio.file.Path;

/**
 * One javac-bound RouterFunctions.route registration site (#267): the
 * call site plus the method-referenced handler member it binds. The
 * handler's source file is guaranteed SELECTED (the provenance rule:
 * a class-file-origin handler declines — no source anchor exists for
 * the {@code handler_method} evidence).
 */
record RouterRouteCallSite(
    Path file,
    int line,
    String spelling,
    String handlerMember,
    Path handlerSourceFile,
    int handlerLine,
    String receiverFqn) {}
