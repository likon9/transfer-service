package pet.alexander.transfer_service.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorStatus {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Validation failed"),
    TRANSFER_NOT_FOUND(HttpStatus.NOT_FOUND, "Transfer not found"),
    IDEMPOTENCY_KEY_CONFLICT(HttpStatus.CONFLICT, "Idempotency key already used with a different request"),
    REQUEST_IN_PROGRESS(HttpStatus.CONFLICT, "Request with this key is still being processed"),
    INVALID_TRANSFER_STATE(HttpStatus.CONFLICT, "Operation is not allowed in the current transfer status"),
    SAME_ACCOUNT(HttpStatus.UNPROCESSABLE_ENTITY, "Source and destination accounts must differ"),
    PER_TRANSFER_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_ENTITY, "Per-transfer limit exceeded"),
    DAILY_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_ENTITY, "Daily limit exceeded"),
    ACCOUNTS_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Accounts service is unavailable"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error");

    private final HttpStatus status;
    private final String title;
}
