package demo;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
@Qualifier("primary")
public class InMemoryAccountRepository implements AccountRepository {

  @Override
  public <S extends Account> S save(S entity) {
    return entity;
  }

  @Override
  public long count() {
    return 0;
  }
}
