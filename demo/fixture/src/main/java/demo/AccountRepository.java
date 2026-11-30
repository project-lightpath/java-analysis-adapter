package demo;

public interface AccountRepository
    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
  Account findByAccountNumber(String number);
}
