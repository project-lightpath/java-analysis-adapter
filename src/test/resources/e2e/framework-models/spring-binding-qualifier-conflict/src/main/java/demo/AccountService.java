package demo;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service
public class AccountService {

  private final AccountRepository accountRepository;

  @Autowired
  public AccountService(@Qualifier("primary") AccountRepository accountRepository) {
    this.accountRepository = accountRepository;
  }

  public void create(Account account) {
    accountRepository.save(account);
  }
}
