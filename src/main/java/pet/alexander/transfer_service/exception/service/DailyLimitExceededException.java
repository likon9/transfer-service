package pet.alexander.transfer_service.exception.service;

import lombok.Getter;

import java.util.UUID;

@Getter
public class DailyLimitExceededException extends RuntimeException {
    private final UUID accountId;
    public DailyLimitExceededException(UUID accountId) {
        super();
        this.accountId = accountId;
    }
}
