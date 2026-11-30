package demo;

public class AccountService {
  private final AccountRepository accountRepository;

  public AccountService(AccountRepository accountRepository) {
    this.accountRepository = accountRepository;
  }

  public Account create(Account account) {
    accountRepository.save(account);
    return accountRepository.findByAccountNumber("x");
  }
}
