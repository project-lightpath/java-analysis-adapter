package demo;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class AccountService {

  private final AccountRepository accountRepository;
  private final String tenant;

  @Autowired
  public AccountService(AccountRepository accountRepository, String tenant) {
    this.accountRepository = accountRepository;
    this.tenant = tenant;
  }

  public void create(Account account) {
    accountRepository.save(account);
  }
}
