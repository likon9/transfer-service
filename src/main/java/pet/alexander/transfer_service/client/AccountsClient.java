package pet.alexander.transfer_service.client;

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

    public OperationResponseDto debit(UUID accountId, OperationRequestDto request) {
        return post(accountId, "debit", request);
    }

    public OperationResponseDto credit(UUID accountId, OperationRequestDto request) {
        return post(accountId, "credit", request);
    }

    // для reverse нужен отдельный DTO запроса (transferId, operationType, reason)

    private OperationResponseDto post(UUID accountId, String operation, Object body) {
        try {
            return accountsRestClient.post()
                    .uri("/api/v1/internal/accounts/{accountId}/{operation}", accountId, operation)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(OperationResponseDto.class);
        } catch (HttpClientErrorException e) {          // 4xx: бизнес-отказ Accounts
            ErrorResponseDto error = e.getResponseBodyAs(ErrorResponseDto.class);
            String code = error != null ? error.code() : "ACCOUNTS_ERROR";
            String message = error != null ? error.errorMessage() : e.getMessage();
            throw new AccountsRejectedException(code, message);
        } catch (HttpServerErrorException | ResourceAccessException e) {  // 5xx, таймаут, нет связи
            throw new AccountsUnavailableException(e);
        }
    }

    public OperationResponseDto reverse(UUID accountId, ReverseRequestDto request) {
        return post(accountId, "reverse", request);
    }
}
