package demo;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class TransferService {

  private final TransferRepository transferRepository;

  @Autowired
  public TransferService(TransferRepository transferRepository) {
    this.transferRepository = transferRepository;
  }

  public void transfer(TransferRecord record) {
    transferRepository.save(record);
  }
}
