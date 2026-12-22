package org.vvs.valimbavaka.feature.expense.mapper;

import org.jspecify.annotations.Nullable;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import org.vvs.valimbavaka.feature.expense.domain.Expense;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseRDto;

/** Read-only: an expense is created through {@link Expense#record}. */
@Mapper(
        componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface ExpenseMapper {

    @Mapping(target = "categoryLabel", expression = "java(expense.getCategory().label())")
    @Mapping(target = "paymentLabel", expression = "java(expense.getPaymentMethod().label())")
    @Mapping(target = "statusLabel", expression = "java(expense.getStatus().label())")
    ExpenseRDto toRDto(Expense expense, @Nullable String stockLocationLabel);
}
