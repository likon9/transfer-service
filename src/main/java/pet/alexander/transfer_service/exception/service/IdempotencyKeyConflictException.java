package pet.alexander.transfer_service.exception.service;

import lombok.Getter;

@Getter
public class IdempotencyKeyConflictException extends RuntimeException {
    private final String idempotencyKey;
    public IdempotencyKeyConflictException(String idempotencyKey) {
        super();
        this.idempotencyKey = idempotencyKey;
    }
}
