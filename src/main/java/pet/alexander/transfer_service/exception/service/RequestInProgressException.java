package pet.alexander.transfer_service.exception.service;

import lombok.Getter;

@Getter
public class RequestInProgressException extends RuntimeException {
    private final String idempotencyKey;
    public RequestInProgressException(String idempotencyKey) {
        super();
        this.idempotencyKey = idempotencyKey;
    }
}