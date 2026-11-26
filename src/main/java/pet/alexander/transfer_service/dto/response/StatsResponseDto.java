package pet.alexander.transfer_service.dto.response;

import java.time.LocalDate;
import java.util.List;

public record StatsResponseDto(
        LocalDate from,
        LocalDate to,
        List<DailyStatsDto> items,
        StatsTotalsDto totals
) {}
