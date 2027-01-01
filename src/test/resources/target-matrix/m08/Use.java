package p;
sealed interface S permits A {}
final class A implements @Outer.Mark S {}
