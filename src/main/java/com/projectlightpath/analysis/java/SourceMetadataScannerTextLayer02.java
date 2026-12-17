package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer02 extends SourceMetadataScannerTextLayer01 {

  /**
   * #274 item 1 (4918885360): the same name-tail shape as
   * TextLayer19's POST_NAME_DIMS relocation — the identifier part is
   * ungrouped; group 1 is the bracket ranks appended to the returned
   * type. Hoisted per the impl-review round-1 finding 7.
   */
  private static final java.util.regex.Pattern POST_NAME_DIMS =
      java.util.regex.Pattern
          .compile("[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*((?:\\[\\])+)");

  SourceMetadataScannerTextLayer02(AnalysisContext context) {
    super(context);
  }



static boolean startsKeyword(String source, int start, String keyword) {
    return start >= 0
        && start + keyword.length() <= source.length()
        && source.startsWith(keyword, start)
        && (start == 0 || !Character.isJavaIdentifierPart(source.charAt(start - 1)))
        && (start + keyword.length() == source.length()
            || !Character.isJavaIdentifierPart(source.charAt(start + keyword.length())));
  }

static int methodBodyOpening(String source, int ownerStart) {
    int parentheses = 0;
    int brackets = 0;
    for (int index = ownerStart; index < source.length(); index++) {
      switch (source.charAt(index)) {
        case '(' -> parentheses++;
        case ')' -> parentheses = Math.max(0, parentheses - 1);
        case '[' -> brackets++;
        case ']' -> brackets = Math.max(0, brackets - 1);
        case '{' -> {
          if (parentheses == 0 && brackets == 0) {
            return index;
          }
        }
        default -> { }
      }
    }
    return -1;
  }

static int enclosingBlockOpening(String source, int methodOpening, int target) {
    List<Integer> blocks = new ArrayList<>();
    blocks.add(methodOpening);
    for (int index = methodOpening + 1; index < Math.min(target, source.length()); index++) {
      char character = source.charAt(index);
      if (character == '{') {
        blocks.add(index);
      } else if (character == '}' && blocks.size() > 1) {
        blocks.remove(blocks.size() - 1);
      }
    }
    return blocks.get(blocks.size() - 1);
  }

static int quotedArgumentEnd(String source, int start, int closing) {
    boolean escaped = false;
    for (int index = start; index < closing; index++) {
      char character = source.charAt(index);
      if (character == '"' && !escaped) {
        return index;
      }
      escaped = character == '\\' && !escaped;
      if (character != '\\') {
        escaped = false;
      }
    }
    return -1;
  }

static String parameterType(String parameter) {
    // CR3 §14.2 (round-10, 4917185133 — the tab-separated parameter
    // class, the TextLayer02 arm): the separator index is computed
    // on a whitespace-normalized length-preserving copy, and the
    // `final` modifier strip is whitespace-tolerant (`final\s+`) —
    // the former ASCII-space literals left `String\tx` rendering as
    // `Stringx` and `final\tString\tx` as `finalString`, corrupting
    // the javac-descriptor repair paths (JavacAnnotationAccess,
    // JavacOverloadBijection).
    // #280 R15 T7 (4935586449): the per-segment LINEAR strip (the
    // TextLayer19 arm's form) — a spaced qualified annotation loses
    // its WHOLE qualified name (the former compact @[A-Za-z_][\w.]*
    // left the `. enterprise . event . Observes' residue, corrupting
    // the javac-descriptor repair rendering —
    // `.enterprise.event.ObservesString'). Never the [\w.]* form (the
    // T8 backtracking class).
    String normalized = parameter.trim()
        .replaceAll("@" + SourceMetadataScannerTextLayer09.ANNOTATION_QUALIFIED_NAME + "", "")
        .replaceAll("\\bfinal\\s+", "")
        .trim();
    int nameSeparator = normalized.replaceAll("\\s", " ").lastIndexOf(' ');
    if (nameSeparator > 0) {
      // #274 item 1 (4918885360): the post-name `[]` ranks belong to
      // the type — the same relocation as TextLayer19.parameters, run
      // on the discarded name tail before the varargs/whitespace
      // normalizations compose. RECEIPTED RESIDUAL (a bracket group
      // separated from the name, `Foo x []`, corrupts this arm —
      // TextLayer19's parameters arm FIXED that shape in #284's
      // CR-5 collapse; the residual lives only here,
      // PLAN-243-CR3-R13 REV 5 item 4 / R14 REV 3 finding 6).
      String namePart = normalized.substring(nameSeparator + 1).trim();
      java.util.regex.Matcher postNameDims = POST_NAME_DIMS.matcher(namePart);
      normalized = postNameDims.matches()
          ? normalized.substring(0, nameSeparator).trim() + postNameDims.group(1)
          : normalized.substring(0, nameSeparator).trim();
    }
    return normalized.replace("...", "[]").replaceAll("\\s+", "");
  }

  /** Reads one source file while preserving the scanner's unchecked failure contract. */
static String readSource(Path path) {
    try {
      return Files.readString(path);
    } catch (IOException error) {
      throw new IllegalStateException("cannot read Java source " + path, error);
    }
  }

  /** Skips closing braces captured by METHOD before resolving declaration ownership. */
static int declarationStart(SourceFile file, int start) {
    String source = file.structuralSource();
    int position = Math.max(0, start);
    while (position < source.length()) {
      char current = source.charAt(position);
      if (current != '}' && !Character.isWhitespace(current)) {
        break;
      }
      position++;
    }
    return position;
  }

static boolean isControlFlowKeyword(String name) {
    return switch (name) {
      case "if", "for", "while", "switch", "catch", "try", "synchronized" -> true;
      default -> false;
    };
  }

static String memberHeader(String source, int opening) {
    int start = opening - 1;
    while (start >= 0 && ";{}".indexOf(source.charAt(start)) < 0) {
      start--;
    }
    return source.substring(start + 1, opening).trim();
  }

  /** Reference brace depth over an arbitrary source; used by tests and non-file strings. */
static int braceDepthAt(String source, int index) {
    int depth = 0;
    for (int position = 0; position < Math.min(index, source.length()); position++) {
      if (source.charAt(position) == '{') {
        depth++;
      } else if (source.charAt(position) == '}') {
        depth = Math.max(0, depth - 1);
      }
    }
    return depth;
  }

  /** Brace depth over the per-file literal-masked source, answered by index. */
  static int braceDepthAt(SourceFile file, int index) {
    return SourceMetadataScannerFileExtracts.of(file).braceDepthAt(index);
  }
}
