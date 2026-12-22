package org.vvs.valimbavaka.feature.invoice.mapper;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import org.vvs.valimbavaka.feature.invoice.domain.SalesBookEntry;
import org.vvs.valimbavaka.feature.invoice.domain.SalesBookEntryType;
import org.vvs.valimbavaka.feature.invoice.dto.SalesBookRowRDto;
import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

/** Read-only: turns a line of the sales book into its row, with the French labels printed in the files. */
@Mapper(
        componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface SalesBookMapper {

    @Mapping(target = "paymentMethod", source = "entry", qualifiedByName = "paymentsLabel")
    SalesBookRowRDto toRDto(SalesBookEntry entry);

    /** E.g. {@code Espèces}, or {@code Espèces 50 000 + MVola 30 000} for a shared payment (VTE-05). */
    @Named("paymentsLabel")
    default String paymentsLabel(SalesBookEntry entry) {
        var detail = entry.getPaymentDetail();
        if (detail == null) {
            return paymentLabel(entry.getPaymentMethod());
        }
        // One instance per call: DecimalFormat is not thread-safe
        var symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        var format = new DecimalFormat("#,##0.##", symbols);
        return Arrays.stream(detail.split(","))
                .map(part -> part.split(":"))
                .map(part -> paymentLabel(part[0]) + " " + format.format(new BigDecimal(part[1])))
                .collect(Collectors.joining(" + "));
    }

    /** The label of the payment method printed for the accounting; an unknown code is kept as it is. */
    default String paymentLabel(String code) {
        return Arrays.stream(PaymentMethod.values())
                .filter(method -> method.name().equals(code))
                .map(PaymentMethod::label)
                .findFirst()
                .orElse(code);
    }

    default String typeLabel(SalesBookEntryType type) {
        return type == SalesBookEntryType.CREDIT_NOTE ? "Avoir" : "Facture";
    }

    default @Nullable String statusLabel(@Nullable OperationStatus status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case VALIDATED -> "Validée";
            case CANCELLED -> "Annulée";
            case REVERSED -> "Contre-passée";
        };
    }
}
