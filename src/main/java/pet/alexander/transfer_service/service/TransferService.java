package pet.alexander.transfer_service.service;

import org.springframework.data.domain.Pageable;
import pet.alexander.transfer_service.dto.request.AccountTransfersFilterDto;
import pet.alexander.transfer_service.dto.request.CreateTransferRequestDto;
import pet.alexander.transfer_service.dto.request.StatsRequestDto;
import pet.alexander.transfer_service.dto.request.TransferFilterDto;
import pet.alexander.transfer_service.dto.response.CreateTransferResult;
import pet.alexander.transfer_service.dto.response.PageResponseDto;
import pet.alexander.transfer_service.dto.response.StatsResponseDto;
import pet.alexander.transfer_service.dto.response.TransferResponseDto;

import java.util.UUID;

public interface TransferService {
    CreateTransferResult createTransfer(String idempotencyKey, CreateTransferRequestDto request);

    TransferResponseDto getTransfer(UUID transferId);

    PageResponseDto<TransferResponseDto> getTransfers(TransferFilterDto filter, Pageable pageable);

    TransferResponseDto cancelTransfer(UUID transferId);

    PageResponseDto<TransferResponseDto> getAccountTransfers(UUID accountId, AccountTransfersFilterDto filter, Pageable pageable);

    StatsResponseDto getStats(StatsRequestDto request);

    TransferResponseDto retryTransfer(UUID transferId);
}
