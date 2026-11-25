package pet.alexander.transfer_service.exception.service;

import lombok.Getter;
import pet.alexander.transfer_service.data.constant.TransferStatus;

import java.util.UUID;

@Getter
public class InvalidTransferStateException extends RuntimeException {
    private final UUID transferId;
    private final TransferStatus status;
    public InvalidTransferStateException(UUID transferId, TransferStatus status) {
        super();
        this.transferId = transferId;
        this.status = status;
    }
}
