package p;
sealed interface S permits A {}
final class A implements @MarkHolder.Mark S {}
