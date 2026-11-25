package pet.alexander.transfer_service.exception.service;

import lombok.Getter;

import java.util.UUID;

@Getter
public class SameAccountException extends RuntimeException {
    private final UUID accountId;
    public SameAccountException(UUID accountId) {
        super();
        this.accountId = accountId;
    }
}
