package pet.alexander.transfer_service.controller;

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
import pet.alexander.transfer_service.dto.request.TransferFilterDto;
import pet.alexander.transfer_service.dto.response.CreateTransferResult;
import pet.alexander.transfer_service.dto.response.PageResponseDto;
import pet.alexander.transfer_service.dto.response.TransferResponseDto;
import pet.alexander.transfer_service.service.TransferService;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @PostMapping("/transfers")
    public ResponseEntity<TransferResponseDto> createTransfer(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateTransferRequestDto request) {

        CreateTransferResult result = transferService.createTransfer(idempotencyKey, request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.transfer());
    }

    @GetMapping("/transfers/{transferId}")
    public ResponseEntity<TransferResponseDto> getTransfer(
            @PathVariable("transferId") UUID transferId) {
        return ResponseEntity.ok(transferService.getTransfer(transferId));
    }

    @GetMapping("/transfers")
    public ResponseEntity<PageResponseDto<TransferResponseDto>> getTransfers(
            TransferFilterDto filter,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(transferService.getTransfers(filter, pageable));
    }

    @PostMapping("/transfers/{transferId}/cancel")
    public ResponseEntity<TransferResponseDto> cancelTransfer(@PathVariable UUID transferId) {
        return ResponseEntity.ok(transferService.cancelTransfer(transferId));
    }

    @GetMapping("/accounts/{accountId}/transfers")
    public ResponseEntity<PageResponseDto<TransferResponseDto>> getAccountTransfers(
            @PathVariable UUID accountId,
            AccountTransfersFilterDto filter,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(transferService.getAccountTransfers(accountId, filter, pageable));
    }
}
