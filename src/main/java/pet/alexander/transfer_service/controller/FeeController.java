package pet.alexander.transfer_service.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pet.alexander.transfer_service.dto.request.FeeCalculationRequestDto;
import pet.alexander.transfer_service.dto.response.FeeResponseDto;
import pet.alexander.transfer_service.service.FeeService;

@RestController
@RequestMapping("/api/v1/fees")
@RequiredArgsConstructor
public class FeeController {

    private final FeeService feeService;

    @GetMapping("/calculate")
    public ResponseEntity<FeeResponseDto> calculate(@Valid FeeCalculationRequestDto request) {
        return ResponseEntity.ok(feeService.calculate(request));
    }
}
