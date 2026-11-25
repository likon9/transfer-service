package pet.alexander.transfer_service.exception.handler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.convert.ConversionFailedException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import pet.alexander.transfer_service.exception.ErrorResponseDto;
import pet.alexander.transfer_service.exception.ErrorStatus;
import pet.alexander.transfer_service.exception.service.*;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(TransferNotFoundException.class)
    public ResponseEntity<ErrorResponseDto> handleTransferNotFound(TransferNotFoundException ex) {
        log.warn("Перевод не найден: {}", ex.getTransferId());
        return response(ErrorStatus.TRANSFER_NOT_FOUND);
    }

    @ExceptionHandler(IdempotencyKeyConflictException.class)
    public ResponseEntity<ErrorResponseDto> handleIdempotencyConflict(IdempotencyKeyConflictException ex) {
        log.warn("Ключ идемпотентности уже использован с другим запросом: {}", ex.getIdempotencyKey());
        return response(ErrorStatus.IDEMPOTENCY_KEY_CONFLICT);
    }

    @ExceptionHandler(RequestInProgressException.class)
    public ResponseEntity<ErrorResponseDto> handleRequestInProgress(RequestInProgressException ex) {
        log.warn("Запрос с ключом {} ещё обрабатывается", ex.getIdempotencyKey());
        return response(ErrorStatus.REQUEST_IN_PROGRESS);
    }

    @ExceptionHandler(InvalidTransferStateException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidTransferState(InvalidTransferStateException ex) {
        log.warn("Перевод {} в статусе {}, операция недопустима", ex.getTransferId(), ex.getStatus());
        return response(ErrorStatus.INVALID_TRANSFER_STATE);
    }

    @ExceptionHandler(SameAccountException.class)
    public ResponseEntity<ErrorResponseDto> handleSameAccount(SameAccountException ex) {
        log.warn("Перевод на тот же счёт: {}", ex.getAccountId());
        return response(ErrorStatus.SAME_ACCOUNT);
    }

    @ExceptionHandler(PerTransferLimitExceededException.class)
    public ResponseEntity<ErrorResponseDto> handlePerTransferLimit(PerTransferLimitExceededException ex) {
        log.warn("Превышен лимит на один перевод, счёт {}", ex.getAccountId());
        return response(ErrorStatus.PER_TRANSFER_LIMIT_EXCEEDED);
    }

    @ExceptionHandler(DailyLimitExceededException.class)
    public ResponseEntity<ErrorResponseDto> handleDailyLimit(DailyLimitExceededException ex) {
        log.warn("Превышен суточный лимит, счёт {}", ex.getAccountId());
        return response(ErrorStatus.DAILY_LIMIT_EXCEEDED);
    }

    // подстраховка: обычно это исключение ловит сервис переводов и ставит статус FAILED
    @ExceptionHandler(AccountsUnavailableException.class)
    public ResponseEntity<ErrorResponseDto> handleAccountsUnavailable(AccountsUnavailableException ex) {
        log.error("Accounts Service недоступен: {}", ex.getMessage());
        return response(ErrorStatus.ACCOUNTS_UNAVAILABLE);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDto> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.warn("Ошибка валидации: {}", message);
        return ResponseEntity
                .status(ErrorStatus.VALIDATION_ERROR.getStatus())
                .body(new ErrorResponseDto(ErrorStatus.VALIDATION_ERROR.name(), message));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponseDto> handleMissingHeader(MissingRequestHeaderException ex) {
        log.warn("Не передан заголовок: {}", ex.getHeaderName());
        return ResponseEntity
                .status(ErrorStatus.VALIDATION_ERROR.getStatus())
                .body(new ErrorResponseDto(ErrorStatus.VALIDATION_ERROR.name(),
                        "Missing header: " + ex.getHeaderName()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            IllegalArgumentException.class,
            ConversionFailedException.class})
    public ResponseEntity<ErrorResponseDto> handleBadRequest(Exception ex) {
        log.warn("Некорректный запрос: {}", ex.getMessage());
        return response(ErrorStatus.VALIDATION_ERROR);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDto> handleUnexpected(Exception ex) {
        log.error("Непредвиденная ошибка", ex);
        return response(ErrorStatus.INTERNAL_ERROR);
    }

    private ResponseEntity<ErrorResponseDto> response(ErrorStatus errorStatus) {
        return ResponseEntity
                .status(errorStatus.getStatus())
                .body(new ErrorResponseDto(errorStatus.name(), errorStatus.getTitle()));
    }
}
