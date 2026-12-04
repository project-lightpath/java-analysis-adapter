package demo;

public class App {

  public String persist(Repository repository, String value) {
    return repository.save(value);
  }
}
