package demo;

public class OtherService {
  private final AccountRepository accountRepository;

  public OtherService(AccountRepository accountRepository) {
    this.accountRepository = accountRepository;
  }

  public void touch(Account account) {
    accountRepository.save(account);
  }
}
