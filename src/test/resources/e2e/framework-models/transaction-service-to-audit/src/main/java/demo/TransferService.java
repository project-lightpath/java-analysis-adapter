package demo;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {

  private final AuditLog auditLog;

  public TransferService(AuditLog auditLog) {
    this.auditLog = auditLog;
  }

  @Transactional
  public void transfer() {
    auditLog.record("transfer");
  }
}
