package pet.alexander.transfer_service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pet.alexander.transfer_service.dto.request.AccountTransfersFilterDto;
import pet.alexander.transfer_service.dto.request.CreateTransferRequestDto;
import pet.alexander.transfer_service.dto.request.StatsRequestDto;
import pet.alexander.transfer_service.dto.request.TransferFilterDto;
import pet.alexander.transfer_service.dto.response.CreateTransferResult;
import pet.alexander.transfer_service.dto.response.PageResponseDto;
import pet.alexander.transfer_service.dto.response.StatsResponseDto;
import pet.alexander.transfer_service.dto.response.TransferResponseDto;
import pet.alexander.transfer_service.service.TransferService;

import java.util.UUID;

@Tag(name = "Transfers", description = "Переводы между счетами")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @Operation(summary = "Создание перевода")
    @PostMapping("/transfers")
    public ResponseEntity<TransferResponseDto> createTransfer(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateTransferRequestDto request) {

        CreateTransferResult result = transferService.createTransfer(idempotencyKey, request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.transfer());
    }

    @Operation(summary = "Получение перевода")
    @GetMapping("/transfers/{transferId}")
    public ResponseEntity<TransferResponseDto> getTransfer(
            @PathVariable("transferId") UUID transferId) {
        return ResponseEntity.ok(transferService.getTransfer(transferId));
    }

    @Operation(summary = "Получение списка переводов")
    @GetMapping("/transfers")
    public ResponseEntity<PageResponseDto<TransferResponseDto>> getTransfers(
            TransferFilterDto filter,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(transferService.getTransfers(filter, pageable));
    }

    @Operation(summary = "Отмена перевода")
    @PostMapping("/transfers/{transferId}/cancel")
    public ResponseEntity<TransferResponseDto> cancelTransfer(@PathVariable UUID transferId) {
        return ResponseEntity.ok(transferService.cancelTransfer(transferId));
    }

    @Operation(summary = "Получение списка переводов по  счету")
    @GetMapping("/accounts/{accountId}/transfers")
    public ResponseEntity<PageResponseDto<TransferResponseDto>> getAccountTransfers(
            @PathVariable UUID accountId,
            AccountTransfersFilterDto filter,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(transferService.getAccountTransfers(accountId, filter, pageable));
    }

    @Operation(summary = "Получение статистики")
    @GetMapping("/transfers/stats")
    public ResponseEntity<StatsResponseDto> getStats(@Valid StatsRequestDto request) {
        return ResponseEntity.ok(transferService.getStats(request));
    }

    @Operation(summary = "Повтор перевода")
    @PostMapping("/transfers/{transferId}/retry")
    public ResponseEntity<TransferResponseDto> retryTransfer(@PathVariable UUID transferId) {
        return ResponseEntity.ok(transferService.retryTransfer(transferId));
    }
}
