package p;
sealed interface S permits A {}
final class A implements @Child.Mark S {}
