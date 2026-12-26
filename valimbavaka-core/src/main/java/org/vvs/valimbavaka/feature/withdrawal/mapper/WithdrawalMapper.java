package org.vvs.valimbavaka.feature.withdrawal.mapper;

import org.jspecify.annotations.Nullable;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import org.vvs.valimbavaka.feature.withdrawal.domain.Withdrawal;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalPreparationRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalRDto;

/** Read-only: a withdrawal is created through {@link Withdrawal#record}. */
@Mapper(
        componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface WithdrawalMapper {

    @Mapping(target = "statusLabel", expression = "java(withdrawal.getStatus().label())")
    WithdrawalRDto toRDto(Withdrawal withdrawal, @Nullable String stockLocationLabel);

    WithdrawalPreparationRDto toPreparation(Withdrawal withdrawal);
}
