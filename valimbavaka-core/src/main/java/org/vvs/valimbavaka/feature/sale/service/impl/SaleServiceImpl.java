package org.vvs.valimbavaka.feature.sale.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.sale.domain.Sale;
import org.vvs.valimbavaka.feature.sale.domain.SaleCommand;
import org.vvs.valimbavaka.feature.sale.domain.SaleHeader;
import org.vvs.valimbavaka.feature.sale.domain.SaleLineCommand;
import org.vvs.valimbavaka.feature.sale.domain.SalePayment;
import org.vvs.valimbavaka.feature.sale.domain.SalePurchaseCost;
import org.vvs.valimbavaka.feature.sale.domain.SaleReplay;
import org.vvs.valimbavaka.feature.sale.dto.SaleFormRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleLineWDto;
import org.vvs.valimbavaka.feature.sale.dto.SalePromotionRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleWDto;
import org.vvs.valimbavaka.feature.sale.mapper.SaleMapper;
import org.vvs.valimbavaka.feature.sale.repository.SaleRepository;
import org.vvs.valimbavaka.feature.sale.service.SaleService;

@Service
@Transactional(readOnly = true)
public class SaleServiceImpl implements SaleService {

    private static final Logger log = LoggerFactory.getLogger(SaleServiceImpl.class);

    private final SaleRepository saleRepository;
    private final SaleMapper saleMapper;
    private final BusinessDayService businessDayService;
    private final SalePolicy policy;
    private final SaleLedger ledger;
    private final SaleFormAssembler formAssembler;
    private final SaleDiscounts discounts;
    private final SaleCosts costs;

    SaleServiceImpl(
            SaleRepository saleRepository,
            SaleMapper saleMapper,
            BusinessDayService businessDayService,
            SalePolicy policy,
            SaleLedger ledger,
            SaleFormAssembler formAssembler,
            SaleDiscounts discounts,
            SaleCosts costs) {
        this.saleRepository = saleRepository;
        this.saleMapper = saleMapper;
        this.businessDayService = businessDayService;
        this.policy = policy;
        this.ledger = ledger;
        this.formAssembler = formAssembler;
        this.discounts = discounts;
        this.costs = costs;
    }

    @Override
    @Transactional
    public SaleRDto record(SaleCommand command) {
        return register(command, null);
    }

    private SaleRDto register(SaleCommand command, @Nullable UUID requestKey) {
        var day = businessDayService.requireOpenDay();
        var checked = policy.check(command);
        var header = new SaleHeader(
                day.id(),
                day.businessDate(),
                checked.channel().id(),
                checked.channel().stockLocationId(),
                command.sellerId(),
                command.paymentMethod(),
                command.otherPayments(),
                requestKey);
        var lines = costs.freeze(checked.lines());
        var discount = discounts.of(command, lines);
        var number = "VTE-%04d".formatted(saleRepository.nextNumber());
        var sale = saleRepository.save(Sale.record(number, header, lines, discount));
        post(sale, command, checked.channel().label());
        log.info(
                "Vente {} enregistrée ({} ligne(s))",
                sale.getNumber(),
                sale.getLines().size());
        return saleMapper.toRDto(sale);
    }

    /** The customer of an agreed discount or of a sale made offline has the price already: no usage limit stops it. */
    private void post(Sale sale, SaleCommand command, String channelLabel) {
        var replay = command.replay();
        if (command.agreedDiscount() == null && replay == null) {
            ledger.post(sale, channelLabel);
            return;
        }
        ledger.postAgreed(sale, channelLabel);
        if (replay != null) {
            ledger.traceDifference(sale, replay);
        }
    }

    @Override
    @Transactional
    public SaleRDto createSale(SaleWDto request, @Nullable UUID requestKey, @Nullable Instant enteredAt) {
        var recorded = requestKey == null
                ? null
                : saleRepository.findByRequestKey(requestKey).orElse(null);
        if (recorded != null) {
            log.info("Vente {} déjà enregistrée par cette requête : renvoyée telle quelle", recorded.getNumber());
            return saleMapper.toRDto(recorded);
        }
        return register(toCommand(request, enteredAt), requestKey);
    }

    private static SaleCommand toCommand(SaleWDto request, @Nullable Instant enteredAt) {
        var lines = request.lines().stream().map(SaleServiceImpl::toCommand).toList();
        var promoCode = request.promoCode() == null || request.promoCode().isBlank() ? null : request.promoCode();
        return new SaleCommand(
                request.salesChannelId(),
                request.sellerId(),
                request.paymentMethod(),
                lines,
                promoCode,
                null,
                request.specialDiscount(),
                otherPayments(request),
                enteredAt == null ? null : new SaleReplay(enteredAt, request.displayedTotal()));
    }

    private static SaleLineCommand toCommand(SaleLineWDto line) {
        var offered = line.offeredQuantity() == null ? BigDecimal.ZERO : line.offeredQuantity();
        return new SaleLineCommand(line.articleId(), line.quantity(), offered, null);
    }

    private static List<SalePayment> otherPayments(SaleWDto request) {
        var others = request.otherPayments();
        if (others == null) {
            return List.of();
        }
        return others.stream()
                .map(other -> new SalePayment(other.paymentMethod(), other.amount()))
                .toList();
    }

    @Override
    @Transactional
    public SaleRDto cancel(UUID saleId, String reason) {
        var sale = findSale(saleId);
        if (!businessDayService.requireOpenDay().id().equals(sale.getBusinessDayId())) {
            throw new ConflictException("La vente ne peut plus être annulée : sa journée est clôturée.");
        }
        sale.cancel();
        return undo(sale, reason);
    }

    @Override
    @Transactional
    public SaleRDto reverse(UUID saleId, String reason) {
        var sale = findSale(saleId);
        var openDay = businessDayService.requireOpenDay();
        if (openDay.id().equals(sale.getBusinessDayId())) {
            sale.cancel();
        } else {
            sale.reverse(openDay.businessDate());
        }
        return undo(sale, reason);
    }

    private SaleRDto undo(Sale sale, String reason) {
        ledger.unpost(sale, reason.strip());
        log.info("Vente {} : statut {}", sale.getNumber(), sale.getStatus());
        return saleMapper.toRDto(sale);
    }

    @Override
    public SaleRDto getSaleById(UUID saleId) {
        return saleMapper.toRDto(findSale(saleId));
    }

    @Override
    public SalePurchaseCost getPurchaseCost(UUID saleId) {
        return costs.of(findSale(saleId));
    }

    private Sale findSale(UUID saleId) {
        return saleRepository
                .findById(saleId)
                .orElseThrow(() -> new NotFoundException("Vente introuvable : " + saleId));
    }

    @Override
    public SaleFormRDto getForm() {
        return formAssembler.build(saleRepository.peekNextNumber());
    }

    @Override
    public SalePromotionRDto getPromoCode(String code, UUID salesChannelId) {
        return formAssembler.promoCode(code, salesChannelId);
    }
}
