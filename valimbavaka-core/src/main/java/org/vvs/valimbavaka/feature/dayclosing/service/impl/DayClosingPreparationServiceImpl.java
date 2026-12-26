package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashWDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingPreparationWDto;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingCashService;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingPreparationService;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalPreparationService;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalService;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class DayClosingPreparationServiceImpl implements DayClosingPreparationService {

    private static final String CANCEL_REASON = "Préparation annulée à la clôture";

    private final BusinessDayService businessDayService;
    private final DayClosingCashService cashService;
    private final WithdrawalPreparationService preparationService;
    private final WithdrawalService withdrawalService;

    DayClosingPreparationServiceImpl(
            BusinessDayService businessDayService,
            DayClosingCashService cashService,
            WithdrawalPreparationService preparationService,
            WithdrawalService withdrawalService) {
        this.businessDayService = businessDayService;
        this.cashService = cashService;
        this.preparationService = preparationService;
        this.withdrawalService = withdrawalService;
    }

    @Override
    @Transactional
    public ClosingCashRDto prepare(@Nullable LocalDate date, ClosingPreparationWDto request) {
        var day = businessDayService.lockDayToClose(date);
        var count = request.count();
        if (request.amount().compareTo(count.counted()) > 0) {
            throw new BusinessException("Le montant à remettre ne peut pas dépasser les espèces comptées (%s Ar)."
                    .formatted(FrenchNumbers.amount(count.counted())));
        }
        cashService.saveCash(date, new ClosingCashWDto(List.of(count)));
        preparationService.prepare(day.businessDate(), count.locationId(), request.amount());
        return cashService.getCash(date);
    }

    @Override
    @Transactional
    public ClosingCashRDto cancel(@Nullable LocalDate date, UUID locationId) {
        var day = businessDayService.lockOpenDay(date);
        var preparation = preparationService.getPreparations(day.businessDate()).get(locationId);
        if (preparation == null) {
            throw new NotFoundException("Aucun décaissement n'est préparé pour cette caisse.");
        }
        if (preparation.status() != WithdrawalStatus.PREPARED) {
            throw new ConflictException("Ce décaissement est déjà remis : un administrateur peut l'annuler.");
        }
        withdrawalService.cancelWithdrawal(preparation.id(), CANCEL_REASON);
        return cashService.getCash(date);
    }
}
