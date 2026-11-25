package pet.alexander.transfer_service.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pet.alexander.transfer_service.data.model.Transfer;
import pet.alexander.transfer_service.dto.response.TransferResponseDto;

@Mapper(componentModel = "spring")
public interface TransferMapper {

    @Mapping(target = "totalDebited", expression = "java(transfer.getAmount().add(transfer.getFee()))")
    TransferResponseDto toResponse(Transfer transfer);
}
