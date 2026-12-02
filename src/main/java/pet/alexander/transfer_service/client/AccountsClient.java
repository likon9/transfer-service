package pet.alexander.transfer_service.client;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import pet.alexander.transfer_service.dto.request.OperationRequestDto;
import pet.alexander.transfer_service.dto.request.ReverseRequestDto;
import pet.alexander.transfer_service.dto.response.OperationResponseDto;
import pet.alexander.transfer_service.exception.ErrorResponseDto;
import pet.alexander.transfer_service.exception.service.AccountsRejectedException;
import pet.alexander.transfer_service.exception.service.AccountsUnavailableException;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AccountsClient {

    private final RestClient accountsRestClient;

    @Retry(name = "accounts", fallbackMethod = "circuitOpen")
    @CircuitBreaker(name = "accounts")
    public OperationResponseDto debit(UUID accountId, OperationRequestDto request) {
        return post(accountId, "debit", request);
    }

    @Retry(name = "accounts", fallbackMethod = "circuitOpen")
    @CircuitBreaker(name = "accounts")
    public OperationResponseDto credit(UUID accountId, OperationRequestDto request) {
        return post(accountId, "credit", request);
    }

    @Retry(name = "accounts", fallbackMethod = "circuitOpenReverse")
    @CircuitBreaker(name = "accounts")
    public OperationResponseDto reverse(UUID accountId, ReverseRequestDto request) {
        return post(accountId, "reverse", request);
    }

    private OperationResponseDto post(UUID accountId, String operation, Object body) {
        try {
            return accountsRestClient.post()
                    .uri("/api/v1/internal/accounts/{accountId}/{operation}", accountId, operation)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(OperationResponseDto.class);
        } catch (HttpClientErrorException e) {
            ErrorResponseDto error = e.getResponseBodyAs(ErrorResponseDto.class);
            String code = error != null ? error.code() : "ACCOUNTS_ERROR";
            String message = error != null ? error.errorMessage() : e.getMessage();
            throw new AccountsRejectedException(code, message);
        } catch (HttpServerErrorException | ResourceAccessException e) {  // 5xx, таймаут, нет связи
            throw new AccountsUnavailableException(e);
        }
    }

    private OperationResponseDto circuitOpen(
            UUID accountId,
            OperationRequestDto request,
            CallNotPermittedException e) {
        throw new AccountsUnavailableException(e);
    }

    private OperationResponseDto circuitOpenReverse(
            UUID accountId,
            ReverseRequestDto request,
            CallNotPermittedException e) {
        throw new AccountsUnavailableException(e);
    }
}
