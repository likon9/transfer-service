package pet.alexander.transfer_service.exception.service;

public class AccountsUnavailableException extends RuntimeException {
    public AccountsUnavailableException(Throwable cause) {
        super("Accounts Service unavailable", cause);
    }
}
