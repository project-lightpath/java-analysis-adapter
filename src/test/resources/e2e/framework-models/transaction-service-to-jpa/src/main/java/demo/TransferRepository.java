package demo;

import org.springframework.data.repository.CrudRepository;

public interface TransferRepository
    extends CrudRepository<TransferRecord, Long> {}
