package pet.alexander.transfer_service.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pet.alexander.transfer_service.client.AccountsClient;
import pet.alexander.transfer_service.data.constant.TransferStatus;
import pet.alexander.transfer_service.data.model.Transfer;
import pet.alexander.transfer_service.dto.request.OperationRequestDto;
import pet.alexander.transfer_service.dto.request.ReverseRequestDto;
import pet.alexander.transfer_service.exception.service.AccountsRejectedException;
import pet.alexander.transfer_service.exception.service.AccountsUnavailableException;
import pet.alexander.transfer_service.repository.TransferRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class StuckTransferScheduler {

    private static final Duration STUCK_AFTER = Duration.ofMinutes(2);

    private final TransferRepository transferRepository;
    private final AccountsClient accountsClient;

    // раз в минуту, после окончания предыдущего запуска
    @Scheduled(fixedDelay = 60_000)
    public void completeStuckTransfers() {
        Instant threshold = Instant.now().minus(STUCK_AFTER);
        List<Transfer> stuck = transferRepository
                .findByStatusAndUpdatedAtBefore(TransferStatus.DEBITED, threshold);

        if (stuck.isEmpty()) {
            return;
        }
        log.info("Зависших переводов: {}", stuck.size());

        for (Transfer transfer : stuck) {
            try {
                process(transfer);
            } catch (Exception e) {
                // один сломанный перевод не должен останавливать остальные
                log.error("Не удалось обработать перевод {}", transfer.getTransferId(), e);
            }
        }
    }

    private void process(Transfer transfer) {
        // компенсация уже была начата, но не завершилась: зачислять заново нельзя
        if ("REVERSAL_FAILED".equals(transfer.getFailureCode())) {
            reverse(transfer, "CREDIT_FAILED", "Credit failed earlier, reversal completed by scheduler");
            return;
        }

        BigDecimal amount = transfer.getAmount().setScale(2, RoundingMode.HALF_UP);
        try {
            accountsClient.credit(transfer.getToAccountId(), new OperationRequestDto(
                    transfer.getTransferId(), amount,
                    transfer.getCurrency(), transfer.getDescription()));
        } catch (AccountsRejectedException e) {
            // Accounts отказал: зачислить нельзя, возвращаем деньги отправителю
            reverse(transfer, e.getCode(), e.getMessage());
            return;
        } catch (AccountsUnavailableException e) {
            // Accounts недоступен: оставляем как есть, попробуем в следующий раз
            log.warn("Accounts недоступен, перевод {} попробуем позже", transfer.getTransferId());
            return;
        }

        transfer.setStatus(TransferStatus.COMPLETED);
        transfer.setFailureCode(null);
        transfer.setFailureReason(null);
        transferRepository.save(transfer);
        log.info("Перевод {} завершён планировщиком", transfer.getTransferId());
    }

    private void reverse(Transfer transfer, String code, String reason) {
        try {
            accountsClient.reverse(transfer.getFromAccountId(), new ReverseRequestDto(
                    transfer.getTransferId(), "DEBIT", "Completed by scheduler: " + code));
        } catch (AccountsRejectedException | AccountsUnavailableException e) {
            log.warn("Компенсация перевода {} не удалась: {}", transfer.getTransferId(), e.getMessage());
            return;
        }

        transfer.setStatus(TransferStatus.FAILED);
        transfer.setFailureCode(code);
        transfer.setFailureReason(reason != null && reason.length() > 255 ? reason.substring(0, 255) : reason);
        transferRepository.save(transfer);
        log.info("Перевод {} отменён планировщиком, деньги возвращены", transfer.getTransferId());
    }
}
