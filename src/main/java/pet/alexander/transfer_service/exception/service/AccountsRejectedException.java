package pet.alexander.transfer_service.exception.service;

import lombok.Getter;

@Getter
public class AccountsRejectedException extends RuntimeException {
    private final String code;          // INSUFFICIENT_FUNDS, ACCOUNT_BLOCKED, ...
    public AccountsRejectedException(String code, String message) {
        super(message);
        this.code = code;
    }
}
