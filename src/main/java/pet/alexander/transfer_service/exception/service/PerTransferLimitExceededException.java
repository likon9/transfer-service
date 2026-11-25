package pet.alexander.transfer_service.exception.service;

import lombok.Getter;

import java.util.UUID;

@Getter
public class PerTransferLimitExceededException extends RuntimeException {
    private final UUID accountId;
    public PerTransferLimitExceededException(UUID accountId) {
        super();
        this.accountId = accountId;
    }
}
