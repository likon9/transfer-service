package pet.alexander.transfer_service.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import pet.alexander.transfer_service.client.AccountsClient;
import pet.alexander.transfer_service.data.constant.Currency;
import pet.alexander.transfer_service.data.constant.TransferStatus;
import pet.alexander.transfer_service.data.model.Transfer;
import pet.alexander.transfer_service.data.model.TransferLimit;
import pet.alexander.transfer_service.dto.request.CreateTransferRequestDto;
import pet.alexander.transfer_service.dto.request.OperationRequestDto;
import pet.alexander.transfer_service.dto.request.ReverseRequestDto;
import pet.alexander.transfer_service.dto.response.CreateTransferResult;
import pet.alexander.transfer_service.dto.response.FeeResponseDto;
import pet.alexander.transfer_service.dto.response.TransferResponseDto;
import pet.alexander.transfer_service.exception.service.*;
import pet.alexander.transfer_service.mapper.TransferMapper;
import pet.alexander.transfer_service.repository.TransferLimitRepository;
import pet.alexander.transfer_service.repository.TransferRepository;
import pet.alexander.transfer_service.service.impl.TransferServiceImpl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferServiceImplTest {

    private static final String KEY = "key-1";

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private TransferLimitRepository transferLimitRepository;

    @Mock
    private AccountsClient accountsClient;

    @Mock
    private TransferMapper transferMapper;

    @Mock private FeeService feeService;

    @InjectMocks
    private TransferServiceImpl service;

    private final UUID fromId = UUID.randomUUID();
    private final UUID toId = UUID.randomUUID();
    private final UUID transferId = UUID.randomUUID();

    private CreateTransferRequestDto request(String amount) {
        return new CreateTransferRequestDto(fromId,
                toId,
                new BigDecimal(amount),
                Currency.BYN,
                "Rent payment");
    }

    private Transfer existingTransfer(TransferStatus status, String failureCode) {
        return Transfer.builder()
                .transferId(transferId)
                .fromAccountId(fromId)
                .toAccountId(toId)
                .amount(new BigDecimal("1000.0000"))
                .fee(new BigDecimal("5.0000"))
                .currency(Currency.BYN)
                .status(status)
                .failureCode(failureCode)
                .description("Rent payment")
                .idempotencyKey(KEY)
                .requestHash("old-hash")
                .build();
    }

    private void givenFee(String amount, String fee) {
        when(feeService.calculate(any())).thenReturn(new FeeResponseDto(
                new BigDecimal(amount), Currency.BYN, new BigDecimal(fee),
                new BigDecimal(amount).add(new BigDecimal(fee))));
    }

    private void givenSaveAssignsId() {
        when(transferRepository.save(any(Transfer.class))).thenAnswer(inv -> {
            Transfer transfer = inv.getArgument(0);
            if (transfer.getTransferId() == null) {
                transfer.setTransferId(transferId);
            }
            return transfer;
        });
    }

    private void givenSavePassesThrough() {
        when(transferRepository.save(any(Transfer.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private TransferResponseDto givenMapper() {
        TransferResponseDto response = mock(TransferResponseDto.class);
        when(transferMapper.toResponse(any(Transfer.class))).thenReturn(response);
        return response;
    }

    private Transfer lastSaved() {
        ArgumentCaptor<Transfer> captor = ArgumentCaptor.forClass(Transfer.class);
        verify(transferRepository, atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    private void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "expected " + expected + " but was " + actual);
    }

    @Test
    void createTransfer_success_debitsAmountPlusFeeCreditsAmountAndCompletes() {
        givenFee("150.00", "0.75");
        givenSaveAssignsId();
        TransferResponseDto response = givenMapper();

        CreateTransferResult result = service.createTransfer(KEY, request("150.00"));

        ArgumentCaptor<OperationRequestDto> debit = ArgumentCaptor.forClass(OperationRequestDto.class);
        verify(accountsClient).debit(eq(fromId), debit.capture());
        assertMoney("150.75", debit.getValue().amount());
        assertEquals(transferId, debit.getValue().transferId());

        ArgumentCaptor<OperationRequestDto> credit = ArgumentCaptor.forClass(OperationRequestDto.class);
        verify(accountsClient).credit(eq(toId), credit.capture());
        assertMoney("150.00", credit.getValue().amount());
        assertEquals(transferId, credit.getValue().transferId());

        Transfer saved = lastSaved();
        assertEquals(TransferStatus.COMPLETED, saved.getStatus());
        assertMoney("0.75", saved.getFee());
        assertTrue(result.created());
        assertSame(response, result.transfer());
    }

    @Test
    void createTransfer_sameKeySameBody_returnsExistingWithoutNewCalls() {
        CreateTransferRequestDto req = request("150.00");
        Transfer existing = existingTransfer(TransferStatus.COMPLETED, null);
        String hash = ReflectionTestUtils.invokeMethod(service, "hash", req);
        existing.setRequestHash(hash);
        when(transferRepository.findByIdempotencyKey(KEY)).thenReturn(Optional.of(existing));
        TransferResponseDto response = givenMapper();

        CreateTransferResult result = service.createTransfer(KEY, req);

        assertFalse(result.created());
        assertSame(response, result.transfer());
        verify(transferRepository, never()).save(any());
        verifyNoInteractions(accountsClient);
    }

    @Test
    void createTransfer_sameKeyDifferentBody_throwsConflict() {
        Transfer existing = existingTransfer(TransferStatus.COMPLETED, null);
        when(transferRepository.findByIdempotencyKey(KEY)).thenReturn(Optional.of(existing));

        assertThrows(IdempotencyKeyConflictException.class,
                () -> service.createTransfer(KEY, request("150.00")));

        verify(transferRepository, never()).save(any());
        verifyNoInteractions(accountsClient);
    }

    @Test
    void createTransfer_sameKeyStillProcessing_throwsRequestInProgress() {
        CreateTransferRequestDto req = request("150.00");
        Transfer existing = existingTransfer(TransferStatus.DEBITED, null);
        String hash = ReflectionTestUtils.invokeMethod(service, "hash", req);
        existing.setRequestHash(hash);
        when(transferRepository.findByIdempotencyKey(KEY)).thenReturn(Optional.of(existing));

        assertThrows(RequestInProgressException.class, () -> service.createTransfer(KEY, req));

        verifyNoInteractions(accountsClient);
    }

    @Test
    void createTransfer_parallelRequestWithSameKey_throwsRequestInProgress() {
        givenFee("150.00", "0.75");
        when(transferRepository.save(any(Transfer.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThrows(RequestInProgressException.class,
                () -> service.createTransfer(KEY, request("150.00")));

        verifyNoInteractions(accountsClient);
    }

    @Test
    void createTransfer_blankKey_throws() {
        assertThrows(IllegalArgumentException.class,
                () -> service.createTransfer("  ", request("150.00")));

        verifyNoInteractions(transferRepository, accountsClient);
    }

    @Test
    void createTransfer_sameAccount_throwsAndDoesNotSave() {
        CreateTransferRequestDto req = new CreateTransferRequestDto(
                fromId, fromId, new BigDecimal("10.00"), Currency.BYN, null);

        assertThrows(SameAccountException.class, () -> service.createTransfer(KEY, req));

        verify(transferRepository, never()).save(any());
        verifyNoInteractions(accountsClient);
    }

    @Test
    void createTransfer_amountAboveDefaultPerTransferLimit_throws() {
        assertThrows(PerTransferLimitExceededException.class,
                () -> service.createTransfer(KEY, request("5000.01")));

        verify(transferRepository, never()).save(any());
        verifyNoInteractions(accountsClient);
    }

    @Test
    void createTransfer_customPerTransferLimit_isUsedInsteadOfDefault() {
        TransferLimit limit = TransferLimit.builder()
                .accountId(fromId)
                .perTransferLimit(new BigDecimal("100.00"))
                .dailyLimit(new BigDecimal("500.00"))
                .build();
        when(transferLimitRepository.findById(fromId)).thenReturn(Optional.of(limit));

        assertThrows(PerTransferLimitExceededException.class,
                () -> service.createTransfer(KEY, request("150.00")));
    }

    @Test
    void createTransfer_dailyLimitExceeded_throws() {
        when(transferRepository.sumAmountSince(eq(fromId), anyCollection(), any(Instant.class)))
                .thenReturn(new BigDecimal("9900.00"));

        assertThrows(DailyLimitExceededException.class,
                () -> service.createTransfer(KEY, request("200.00")));

        verify(transferRepository, never()).save(any());
        verifyNoInteractions(accountsClient);
    }

    @Test
    void createTransfer_debitRejected_failsWithAccountsCodeAndDoesNotCredit() {
        givenFee("150.00", "0.75");
        givenSaveAssignsId();
        givenMapper();
        when(accountsClient.debit(eq(fromId), any()))
                .thenThrow(new AccountsRejectedException("INSUFFICIENT_FUNDS", "Insufficient funds"));

        CreateTransferResult result = service.createTransfer(KEY, request("150.00"));

        Transfer saved = lastSaved();
        assertEquals(TransferStatus.FAILED, saved.getStatus());
        assertEquals("INSUFFICIENT_FUNDS", saved.getFailureCode());
        assertTrue(result.created());
        verify(accountsClient, never()).credit(any(), any());
        verify(accountsClient, never()).reverse(any(), any());
    }

    @Test
    void createTransfer_debitUnavailable_failsWithAccountsUnavailable() {
        givenFee("150.00", "0.75");
        givenSaveAssignsId();
        givenMapper();
        when(accountsClient.debit(eq(fromId), any()))
                .thenThrow(new AccountsUnavailableException(new RuntimeException("connection refused")));

        service.createTransfer(KEY, request("150.00"));

        Transfer saved = lastSaved();
        assertEquals(TransferStatus.FAILED, saved.getStatus());
        assertEquals("ACCOUNTS_UNAVAILABLE", saved.getFailureCode());
        verify(accountsClient, never()).credit(any(), any());
    }

    @Test
    void createTransfer_creditRejected_reversesDebitAndFails() {
        givenFee("150.00", "0.75");
        givenSaveAssignsId();
        givenMapper();
        when(accountsClient.credit(eq(toId), any()))
                .thenThrow(new AccountsRejectedException("ACCOUNT_CLOSED", "Account is closed"));

        service.createTransfer(KEY, request("150.00"));

        ArgumentCaptor<ReverseRequestDto> reverse = ArgumentCaptor.forClass(ReverseRequestDto.class);
        verify(accountsClient).reverse(eq(fromId), reverse.capture());
        assertEquals(transferId, reverse.getValue().transferId());
        assertEquals("DEBIT", reverse.getValue().operationType());

        Transfer saved = lastSaved();
        assertEquals(TransferStatus.FAILED, saved.getStatus());
        assertEquals("ACCOUNT_CLOSED", saved.getFailureCode());
    }

    @Test
    void createTransfer_creditUnavailable_reversesDebitAndMarksNotRetryable() {
        givenFee("150.00", "0.75");
        givenSaveAssignsId();
        givenMapper();
        when(accountsClient.credit(eq(toId), any()))
                .thenThrow(new AccountsUnavailableException(new RuntimeException("timeout")));

        service.createTransfer(KEY, request("150.00"));

        verify(accountsClient).reverse(eq(fromId), any());
        Transfer saved = lastSaved();
        assertEquals(TransferStatus.FAILED, saved.getStatus());
        // не ACCOUNTS_UNAVAILABLE, иначе retry зачислил бы деньги получателю повторно
        assertEquals("CREDIT_UNAVAILABLE", saved.getFailureCode());
    }

    @Test
    void createTransfer_creditFailsAndReversalFails_staysDebitedForScheduler() {
        givenFee("150.00", "0.75");
        givenSaveAssignsId();
        givenMapper();
        when(accountsClient.credit(eq(toId), any()))
                .thenThrow(new AccountsRejectedException("ACCOUNT_CLOSED", "Account is closed"));
        when(accountsClient.reverse(eq(fromId), any()))
                .thenThrow(new AccountsUnavailableException(new RuntimeException("down")));

        service.createTransfer(KEY, request("150.00"));

        Transfer saved = lastSaved();
        assertEquals(TransferStatus.DEBITED, saved.getStatus());
        assertEquals("REVERSAL_FAILED", saved.getFailureCode());
    }

    @Test
    void getTransfer_found_returnsResponse() {
        Transfer transfer = existingTransfer(TransferStatus.COMPLETED, null);
        when(transferRepository.findById(transferId)).thenReturn(Optional.of(transfer));
        TransferResponseDto response = givenMapper();

        assertSame(response, service.getTransfer(transferId));
    }

    @Test
    void getTransfer_notFound_throws() {
        when(transferRepository.findById(transferId)).thenReturn(Optional.empty());

        assertThrows(TransferNotFoundException.class, () -> service.getTransfer(transferId));
    }

    @Test
    void cancelTransfer_pending_becomesCancelled() {
        Transfer transfer = existingTransfer(TransferStatus.PENDING, null);
        when(transferRepository.findById(transferId)).thenReturn(Optional.of(transfer));
        TransferResponseDto response = givenMapper();

        TransferResponseDto result = service.cancelTransfer(transferId);

        assertEquals(TransferStatus.CANCELLED, transfer.getStatus());
        assertSame(response, result);
    }

    @Test
    void cancelTransfer_completed_throwsAndKeepsStatus() {
        Transfer transfer = existingTransfer(TransferStatus.COMPLETED, null);
        when(transferRepository.findById(transferId)).thenReturn(Optional.of(transfer));

        assertThrows(InvalidTransferStateException.class, () -> service.cancelTransfer(transferId));

        assertEquals(TransferStatus.COMPLETED, transfer.getStatus());
    }

    @Test
    void cancelTransfer_notFound_throws() {
        when(transferRepository.findById(transferId)).thenReturn(Optional.empty());

        assertThrows(TransferNotFoundException.class, () -> service.cancelTransfer(transferId));
    }

    @Test
    void retryTransfer_notFound_throws() {
        when(transferRepository.findById(transferId)).thenReturn(Optional.empty());

        assertThrows(TransferNotFoundException.class, () -> service.retryTransfer(transferId));
    }

    @Test
    void retryTransfer_completed_throws() {
        when(transferRepository.findById(transferId))
                .thenReturn(Optional.of(existingTransfer(TransferStatus.COMPLETED, null)));

        assertThrows(InvalidTransferStateException.class, () -> service.retryTransfer(transferId));

        verifyNoInteractions(accountsClient);
    }

    @Test
    void retryTransfer_failedWithBusinessError_throws() {
        when(transferRepository.findById(transferId))
                .thenReturn(Optional.of(existingTransfer(TransferStatus.FAILED, "INSUFFICIENT_FUNDS")));

        assertThrows(InvalidTransferStateException.class, () -> service.retryTransfer(transferId));

        verifyNoInteractions(accountsClient);
    }

    @Test
    void retryTransfer_failedAtCreditStep_throwsToAvoidDoubleCredit() {
        when(transferRepository.findById(transferId))
                .thenReturn(Optional.of(existingTransfer(TransferStatus.FAILED, "CREDIT_UNAVAILABLE")));

        assertThrows(InvalidTransferStateException.class, () -> service.retryTransfer(transferId));

        verifyNoInteractions(accountsClient);
    }

    @Test
    void retryTransfer_accountsUnavailableBefore_completesWithAmountsInTwoDecimals() {
        Transfer transfer = existingTransfer(TransferStatus.FAILED, "ACCOUNTS_UNAVAILABLE");
        transfer.setFailureReason("Accounts Service unavailable");
        when(transferRepository.findById(transferId)).thenReturn(Optional.of(transfer));
        givenSavePassesThrough();
        givenMapper();

        service.retryTransfer(transferId);

        ArgumentCaptor<OperationRequestDto> debit = ArgumentCaptor.forClass(OperationRequestDto.class);
        verify(accountsClient).debit(eq(fromId), debit.capture());
        assertMoney("1005.00", debit.getValue().amount());
        assertEquals(2, debit.getValue().amount().scale());   // Accounts принимает не больше 2 знаков

        ArgumentCaptor<OperationRequestDto> credit = ArgumentCaptor.forClass(OperationRequestDto.class);
        verify(accountsClient).credit(eq(toId), credit.capture());
        assertMoney("1000.00", credit.getValue().amount());
        assertEquals(2, credit.getValue().amount().scale());

        assertEquals(TransferStatus.COMPLETED, transfer.getStatus());
        assertNull(transfer.getFailureCode());
        assertNull(transfer.getFailureReason());
    }

    @Test
    void retryTransfer_accountsStillUnavailable_staysFailedAndRetryable() {
        Transfer transfer = existingTransfer(TransferStatus.FAILED, "ACCOUNTS_UNAVAILABLE");
        when(transferRepository.findById(transferId)).thenReturn(Optional.of(transfer));
        givenSavePassesThrough();
        givenMapper();
        when(accountsClient.debit(eq(fromId), any()))
                .thenThrow(new AccountsUnavailableException(new RuntimeException("down")));

        service.retryTransfer(transferId);

        assertEquals(TransferStatus.FAILED, transfer.getStatus());
        assertEquals("ACCOUNTS_UNAVAILABLE", transfer.getFailureCode());
        verify(accountsClient, never()).credit(any(), any());
    }

    @Test
    void retryTransfer_creditRejected_reversesDebitAndFails() {
        Transfer transfer = existingTransfer(TransferStatus.FAILED, "ACCOUNTS_UNAVAILABLE");
        when(transferRepository.findById(transferId)).thenReturn(Optional.of(transfer));
        givenSavePassesThrough();
        givenMapper();
        when(accountsClient.credit(eq(toId), any()))
                .thenThrow(new AccountsRejectedException("ACCOUNT_CLOSED", "Account is closed"));

        service.retryTransfer(transferId);

        verify(accountsClient).reverse(eq(fromId), any());
        assertEquals(TransferStatus.FAILED, transfer.getStatus());
        assertEquals("ACCOUNT_CLOSED", transfer.getFailureCode());
    }
}
