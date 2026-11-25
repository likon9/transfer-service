package pet.alexander.transfer_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pet.alexander.transfer_service.data.model.TransferLimit;

import java.util.UUID;

public interface TransferLimitRepository extends JpaRepository<TransferLimit, UUID> {}
