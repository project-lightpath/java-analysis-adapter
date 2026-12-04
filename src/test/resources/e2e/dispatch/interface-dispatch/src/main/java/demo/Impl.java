package demo;

class Impl implements Service {
  @Override
  public int compute(int value) {
    return value * 2;
  }
}
