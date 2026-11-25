package pet.alexander.transfer_service.exception.service;

import lombok.Getter;

import java.util.UUID;

@Getter
public class TransferNotFoundException extends RuntimeException {
    private final UUID transferId;
    public TransferNotFoundException(UUID transferId) {
        super();
        this.transferId = transferId;
    }
}
