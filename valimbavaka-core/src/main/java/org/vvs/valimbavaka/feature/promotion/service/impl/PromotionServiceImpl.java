package org.vvs.valimbavaka.feature.promotion.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.promotion.domain.Promotion;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionBasketLine;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionDetails;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionDiscount;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionPeriod;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionPricing;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionScope;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionStatus;
import org.vvs.valimbavaka.feature.promotion.dto.PromotionRDto;
import org.vvs.valimbavaka.feature.promotion.dto.PromotionWDto;
import org.vvs.valimbavaka.feature.promotion.mapper.PromotionMapper;
import org.vvs.valimbavaka.feature.promotion.repository.PromotionRepository;
import org.vvs.valimbavaka.feature.promotion.service.PromotionService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;

@Service
@Transactional(readOnly = true)
public class PromotionServiceImpl implements PromotionService {

    private static final Logger log = LoggerFactory.getLogger(PromotionServiceImpl.class);

    private static final String RESOURCE_TYPE = "PROMOTION";
    private static final String CODE_ALREADY_USED = "Ce code promo est déjà utilisé par une autre promotion.";
    private static final String LIMIT_REACHED =
            "Cette promotion a atteint son plafond d'utilisation : la vente doit être recalculée.";
    private static final String ALREADY_ENDED = "Cette promotion est déjà terminée.";
    private static final String CODE_UNKNOWN = "Ce code promo n'existe pas.";
    private static final String CODE_NOT_STARTED = "Ce code promo n'est pas encore valable.";
    private static final String CODE_ENDED = "Ce code promo est expiré.";
    private static final String CODE_OTHER_CHANNEL = "Ce code promo ne s'applique pas à ce canal de vente.";
    private static final String CODE_LIMIT_REACHED = "Ce code promo a atteint son plafond d'utilisation.";
    private static final String CODE_WITHOUT_EFFECT = "Ce code promo ne donne aucune remise sur ce panier.";
    private static final Set<String> SORT_FIELDS = Set.of("startsOn", "endsOn", "name", "createdAt");

    private final PromotionRepository promotionRepository;
    private final PromotionMapper promotionMapper;
    private final PromotionRules promotionRules;
    private final JournalService journalService;
    private final Clock clock;

    public PromotionServiceImpl(
            PromotionRepository promotionRepository,
            PromotionMapper promotionMapper,
            PromotionRules promotionRules,
            JournalService journalService,
            Clock clock) {
        this.promotionRepository = promotionRepository;
        this.promotionMapper = promotionMapper;
        this.promotionRules = promotionRules;
        this.journalService = journalService;
        this.clock = clock;
    }

    @Override
    public PageResponse<PromotionRDto> getPromotions(PageQuery query, @Nullable PromotionStatus status) {
        var today = today();
        var pageable = query.toPageable(SORT_FIELDS, "startsOn", SortDirection.DESC);
        var statusFilter = status == null ? PromotionRepository.ANY_STATUS : status.name();
        return PageResponse.from(promotionRepository
                .search(query.searchTerm(), statusFilter, today, pageable)
                .map(promotion -> promotionMapper.toRDto(promotion, promotion.statusOn(today))));
    }

    @Override
    public PromotionRDto getPromotionById(UUID promotionId) {
        return toRDto(findPromotion(promotionId));
    }

    @Override
    public List<PromotionRDto> getActivePromotionsFor(UUID articleId, @Nullable UUID rangeId) {
        var targetIds = rangeId == null ? Set.of(articleId) : Set.of(articleId, rangeId);
        return promotionRepository.findActiveTargeting(targetIds, PromotionScope.ALL, today()).stream()
                .map(promotion -> promotionMapper.toRDto(promotion, PromotionStatus.ACTIVE))
                .toList();
    }

    @Override
    public List<PromotionRDto> getAutomaticPromotions() {
        return promotionRepository.findAutomaticActive(today()).stream()
                .map(promotion -> promotionMapper.toRDto(promotion, PromotionStatus.ACTIVE))
                .toList();
    }

    @Override
    public PromotionDiscount priceBasket(UUID salesChannelId, List<PromotionBasketLine> lines) {
        if (lines.isEmpty()) {
            return PromotionDiscount.NONE;
        }
        return best(promotionRepository.findAutomaticActive(today()), salesChannelId, lines);
    }

    /** The first one wins on a tie. */
    private static PromotionDiscount best(
            List<Promotion> promotions, UUID salesChannelId, List<PromotionBasketLine> lines) {
        return promotions.stream()
                .filter(promotion -> promotion.isOpenTo(salesChannelId))
                .map(promotion -> discountOf(promotion, lines))
                .filter(discount -> discount.amount().signum() > 0)
                .reduce((best, next) -> next.amount().compareTo(best.amount()) > 0 ? next : best)
                .orElse(PromotionDiscount.NONE);
    }

    @Override
    public PromotionRDto getPromotionByCode(String code, UUID salesChannelId) {
        return promotionMapper.toRDto(requireUsable(code, salesChannelId), PromotionStatus.ACTIVE);
    }

    @Override
    public PromotionDiscount priceBasket(UUID salesChannelId, String code, List<PromotionBasketLine> lines) {
        var coded = effectOf(requireUsable(code, salesChannelId), lines);
        return codeUnlessBeaten(coded, priceBasket(salesChannelId, lines));
    }

    @Override
    public PromotionDiscount priceBasketAt(
            Instant soldAt, UUID salesChannelId, @Nullable String code, List<PromotionBasketLine> lines) {
        var now = clock.instant();
        var moment = soldAt.isAfter(now) ? now : soldAt;
        var day = LocalDate.ofInstant(moment, PromotionRules.BUSINESS_ZONE);
        var automatic = lines.isEmpty()
                ? PromotionDiscount.NONE
                : best(promotionRepository.findAutomaticActiveAt(moment, day), salesChannelId, lines);
        if (code == null) {
            return automatic;
        }
        var promotion = findByCode(code);
        requireOpen(promotion, promotion.statusAt(moment, day), salesChannelId);
        return codeUnlessBeaten(effectOf(promotion, lines), automatic);
    }

    private static PromotionDiscount effectOf(Promotion promotion, List<PromotionBasketLine> lines) {
        var coded = discountOf(promotion, lines);
        if (coded.amount().signum() <= 0) {
            throw new BusinessException(CODE_WITHOUT_EFFECT);
        }
        return coded;
    }

    private static PromotionDiscount codeUnlessBeaten(PromotionDiscount coded, PromotionDiscount automatic) {
        return automatic.amount().compareTo(coded.amount()) > 0 ? automatic : coded;
    }

    private static PromotionDiscount discountOf(Promotion promotion, List<PromotionBasketLine> lines) {
        return new PromotionDiscount(
                promotion.getId(),
                promotion.getName(),
                PromotionPricing.discountOf(promotion, lines),
                PromotionPricing.sharesOf(promotion, lines));
    }

    @Override
    @Transactional
    public PromotionRDto createPromotion(PromotionWDto request) {
        var details = toDetails(request);
        promotionRules.check(details, today());
        var code = details.code();
        if (code != null && promotionRepository.existsByCode(code)) {
            throw new ConflictException(CODE_ALREADY_USED);
        }
        Promotion saved = promotionRepository.save(Promotion.create(details));
        journalService.record(
                JournalAction.CREATE, RESOURCE_TYPE, saved.getId(), "Création de la promotion " + saved.getName());
        log.info("Promotion {} créée", saved.getId());
        return toRDto(saved);
    }

    @Override
    @Transactional
    public PromotionRDto stopPromotion(UUID promotionId) {
        var promotion = findPromotion(promotionId);
        if (promotion.statusOn(today()) == PromotionStatus.ENDED) {
            throw new ConflictException(ALREADY_ENDED);
        }
        promotion.stop(clock.instant());
        journalService.record(
                JournalAction.UPDATE, RESOURCE_TYPE, promotionId, "Arrêt de la promotion " + promotion.getName());
        log.info("Promotion {} arrêtée", promotionId);
        return toRDto(promotion);
    }

    @Override
    @Transactional
    public void recordUsage(UUID promotionId) {
        if (promotionRepository.incrementUsage(promotionId) > 0) {
            return;
        }
        if (promotionRepository.findById(promotionId).isEmpty()) {
            throw new NotFoundException("Promotion introuvable : " + promotionId);
        }
        throw new ConflictException(LIMIT_REACHED);
    }

    @Override
    @Transactional
    public void recordAgreedUsage(UUID promotionId) {
        promotionRepository.incrementAgreedUsage(promotionId);
    }

    @Override
    @Transactional
    public void releaseUsage(UUID promotionId) {
        promotionRepository.decrementUsage(promotionId);
    }

    /** The promotion of a typed code if it can be used today on the channel (404 or 422 otherwise). */
    private Promotion requireUsable(String code, UUID salesChannelId) {
        var promotion = findByCode(code);
        requireOpen(promotion, promotion.statusOn(today()), salesChannelId);
        var limit = promotion.getUsageLimit();
        if (limit != null && promotion.getUsageCount() >= limit) {
            throw new BusinessException(CODE_LIMIT_REACHED);
        }
        return promotion;
    }

    private Promotion findByCode(String code) {
        return promotionRepository
                .findByCode(code.strip().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new NotFoundException(CODE_UNKNOWN));
    }

    private static void requireOpen(Promotion promotion, PromotionStatus status, UUID salesChannelId) {
        if (status == PromotionStatus.SCHEDULED) {
            throw new BusinessException(CODE_NOT_STARTED);
        }
        if (status == PromotionStatus.ENDED) {
            throw new BusinessException(CODE_ENDED);
        }
        if (!promotion.isOpenTo(salesChannelId)) {
            throw new BusinessException(CODE_OTHER_CHANNEL);
        }
    }

    private Promotion findPromotion(UUID promotionId) {
        return promotionRepository
                .findById(promotionId)
                .orElseThrow(() -> new NotFoundException("Promotion introuvable : " + promotionId));
    }

    private PromotionRDto toRDto(Promotion promotion) {
        return promotionMapper.toRDto(promotion, promotion.statusOn(today()));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(PromotionRules.BUSINESS_ZONE));
    }

    private static PromotionDetails toDetails(PromotionWDto request) {
        var requestedTargets = request.targetIds();
        var targetIds = requestedTargets == null ? Set.<UUID>of() : Set.copyOf(requestedTargets);
        return new PromotionDetails(
                request.name(),
                request.description(),
                request.kind(),
                request.value(),
                request.code(),
                request.scope(),
                targetIds,
                new PromotionPeriod(request.startsOn(), request.endsOn()),
                Set.copyOf(request.channelIds()),
                request.usageLimit());
    }
}
