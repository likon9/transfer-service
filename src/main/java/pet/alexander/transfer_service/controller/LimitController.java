package pet.alexander.transfer_service.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pet.alexander.transfer_service.dto.request.LimitsResponseDto;
import pet.alexander.transfer_service.dto.request.UpdateLimitsRequestDto;
import pet.alexander.transfer_service.service.TransferLimitService;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/limits")
@RequiredArgsConstructor
public class LimitController {

    private final TransferLimitService transferLimitService;

    @GetMapping("/{accountId}")
    public ResponseEntity<LimitsResponseDto> getLimits(@PathVariable UUID accountId) {
        return ResponseEntity.ok(transferLimitService.getLimits(accountId));
    }

    @PutMapping("/{accountId}")
    public ResponseEntity<LimitsResponseDto> updateLimits(
            @PathVariable UUID accountId,
            @Valid @RequestBody UpdateLimitsRequestDto request) {
        return ResponseEntity.ok(transferLimitService.updateLimits(accountId, request));
    }
}
