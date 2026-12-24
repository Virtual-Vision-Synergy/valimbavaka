package org.vvs.valimbavaka.feature.shooting.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.AuditorAware;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.UnauthorizedException;
import org.vvs.valimbavaka.feature.article.domain.ArticleType;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.shooting.domain.Shooting;
import org.vvs.valimbavaka.feature.shooting.domain.ShootingDraft;
import org.vvs.valimbavaka.feature.shooting.domain.ShootingItem;
import org.vvs.valimbavaka.feature.shooting.domain.ShootingSettlement;
import org.vvs.valimbavaka.feature.shooting.domain.ShootingStatus;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingItemWDto;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingReturnItemWDto;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingReturnWDto;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingWDto;
import org.vvs.valimbavaka.security.AuthenticatedUser;
import org.vvs.valimbavaka.security.AuthenticatedUserLoader;

@ExtendWith(MockitoExtension.class)
class ShootingPolicyTest {

    private static final Instant NOW = Instant.parse("2026-11-08T08:00:00Z");
    private static final UUID LOCATION_ID = UUID.randomUUID();
    private static final UUID ARTICLE_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();

    @Mock
    private ArticleService articleService;

    @Mock
    private ReferentialService referentialService;

    @Mock
    private AuthenticatedUserLoader authenticatedUserLoader;

    @Mock
    private AuditorAware<UUID> auditorAware;

    private ShootingPolicy sut;

    @BeforeEach
    void setUp() {
        sut = new ShootingPolicy(
                articleService,
                referentialService,
                authenticatedUserLoader,
                auditorAware,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void draft_validRequest_copiesArticlesAuthorAndTrimmedNote() {
        // Arrange
        when(referentialService.isActiveStockLocation(LOCATION_ID)).thenReturn(true);
        when(articleService.getArticleById(ARTICLE_ID)).thenReturn(article());
        when(auditorAware.getCurrentAuditor()).thenReturn(Optional.of(USER_ID));
        when(authenticatedUserLoader.findById(USER_ID)).thenReturn(Optional.of(user()));
        var request = request(NOW.plusSeconds(3600), "  Campagne de Noël  ", item(ARTICLE_ID, "2"));

        // Act
        var draft = sut.draft(request);

        // Assert
        assertThat(draft.locationId()).isEqualTo(LOCATION_ID);
        assertThat(draft.takenByName()).isEqualTo("Miora Andria");
        assertThat(draft.note()).isEqualTo("Campagne de Noël");
        assertThat(draft.items()).singleElement().satisfies(line -> {
            assertThat(line.getArticleCode()).isEqualTo("ART-0031");
            assertThat(line.getArticleName()).isEqualTo("Gommage café 200 g");
            assertThat(line.getQuantity()).isEqualByComparingTo("2");
        });
    }

    @Test
    void draft_blankNote_isStoredAsNull() {
        // Arrange
        when(referentialService.isActiveStockLocation(LOCATION_ID)).thenReturn(true);
        when(articleService.getArticleById(ARTICLE_ID)).thenReturn(article());
        when(auditorAware.getCurrentAuditor()).thenReturn(Optional.of(USER_ID));
        when(authenticatedUserLoader.findById(USER_ID)).thenReturn(Optional.of(user()));

        // Act
        var draft = sut.draft(request(NOW.plusSeconds(3600), "   ", item(ARTICLE_ID, "1")));

        // Assert
        assertThat(draft.note()).isNull();
    }

    @Test
    void draft_expectedReturnNotInTheFuture_throwsBusinessException() {
        // Arrange
        var request = request(NOW, null, item(ARTICLE_ID, "1"));

        // Act + Assert
        assertThatThrownBy(() -> sut.draft(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("retour prévu");
        verifyNoInteractions(articleService, referentialService);
    }

    @Test
    void draft_inactiveLocation_throwsBusinessException() {
        // Arrange
        when(referentialService.isActiveStockLocation(LOCATION_ID)).thenReturn(false);
        var request = request(NOW.plusSeconds(3600), null, item(ARTICLE_ID, "1"));

        // Act + Assert
        assertThatThrownBy(() -> sut.draft(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("emplacement");
        verifyNoInteractions(articleService);
    }

    @Test
    void draft_sameArticleTwice_throwsBusinessException() {
        // Arrange
        when(referentialService.isActiveStockLocation(LOCATION_ID)).thenReturn(true);
        var request = request(NOW.plusSeconds(3600), null, item(ARTICLE_ID, "1"), item(ARTICLE_ID, "2"));

        // Act + Assert
        assertThatThrownBy(() -> sut.draft(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("une fois");
        verifyNoInteractions(articleService);
    }

    @Test
    void markReturned_outExit_setsNowAndTheAuthenticatedFullName() {
        // Arrange
        when(auditorAware.getCurrentAuditor()).thenReturn(Optional.of(USER_ID));
        when(authenticatedUserLoader.findById(USER_ID)).thenReturn(Optional.of(user()));
        var shooting = outShooting();

        // Act
        sut.markReturned(shooting);

        // Assert
        assertThat(shooting.getStatus()).isEqualTo(ShootingStatus.RETURNED);
        assertThat(shooting.getReturnedAt()).isEqualTo(NOW);
        assertThat(shooting.getReturnedByName()).isEqualTo("Miora Andria");
    }

    @Test
    void markReturned_withoutSession_throwsUnauthorizedExceptionAndKeepsTheExitOut() {
        // Arrange
        when(auditorAware.getCurrentAuditor()).thenReturn(Optional.empty());
        var shooting = outShooting();

        // Act + Assert
        assertThatThrownBy(() -> sut.markReturned(shooting)).isInstanceOf(UnauthorizedException.class);
        assertThat(shooting.getStatus()).isEqualTo(ShootingStatus.OUT);
    }

    @Test
    void draft_halfAPiece_throwsBusinessExceptionNamingTheArticle() {
        // Arrange
        when(referentialService.isActiveStockLocation(LOCATION_ID)).thenReturn(true);
        when(articleService.getArticleById(ARTICLE_ID)).thenReturn(article());

        // Act + Assert
        assertThatThrownBy(() -> sut.draft(request(NOW.plusSeconds(3600), null, item(ARTICLE_ID, "0.5"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("se compte à la pièce");
    }

    @ParameterizedTest
    @CsvSource({"0.5, 0, 0", "0, 0.5, 0", "0, 0, 0.5"})
    void settlements_halfAPieceReturnedBrokenOrLost_throwsBusinessException(
            String returned, String broken, String lost) {
        // Arrange
        when(articleService.getArticlesByIds(Set.of(ARTICLE_ID))).thenReturn(List.of(article()));

        // Act + Assert
        assertThatThrownBy(() -> sut.settlements(outShooting(), returnOf(returned, broken, lost)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("se compte à la pièce");
    }

    @Test
    void settlements_exitRecordedWithAFractionBeforeTheRule_canStillBeClosed() {
        // Arrange
        when(articleService.getArticlesByIds(Set.of())).thenReturn(List.of());

        // Act
        var settlements = sut.settlements(outShooting("0.5"), returnOf("0.5", "0", "0"));

        // Assert
        assertThat(settlements)
                .singleElement()
                .satisfies(line -> assertThat(line.returned()).isEqualByComparingTo("0.5"));
    }

    @Test
    void settlements_withoutRequest_returnsEverythingStillOut() {
        // Arrange
        var shooting = outShooting("5");
        shooting.settle(
                List.of(new ShootingSettlement(ARTICLE_ID, new BigDecimal("2"), BigDecimal.ONE, BigDecimal.ZERO)));

        // Act
        var settlements = sut.settlements(shooting, null);

        // Assert
        assertThat(settlements).containsExactly(ShootingSettlement.allReturned(ARTICLE_ID, new BigDecimal("2")));
    }

    @Test
    void settlements_nothingOrTheSameArticleTwice_throwsBusinessException() {
        // Arrange
        var line = new ShootingReturnItemWDto(ARTICLE_ID, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO);

        // Act + Assert
        assertThatThrownBy(() -> sut.settlements(outShooting(), returnOf("0", "0", "0")))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> sut.settlements(outShooting(), new ShootingReturnWDto(List.of(line, line))))
                .isInstanceOf(BusinessException.class);
    }

    private static ShootingReturnWDto returnOf(String returned, String broken, String lost) {
        return new ShootingReturnWDto(List.of(new ShootingReturnItemWDto(
                ARTICLE_ID, new BigDecimal(returned), new BigDecimal(broken), new BigDecimal(lost))));
    }

    private static Shooting outShooting() {
        return outShooting("1");
    }

    private static Shooting outShooting(String quantity) {
        var item = ShootingItem.of(ARTICLE_ID, "ART-0031", "Gommage café 200 g", new BigDecimal(quantity));
        var draft = new ShootingDraft(LOCATION_ID, "Miora Andria", NOW.plusSeconds(3600), null, List.of(item));
        return Shooting.open("SHO-0001", draft);
    }

    private static ShootingWDto request(Instant expectedReturnAt, String note, ShootingItemWDto... items) {
        return new ShootingWDto(LOCATION_ID, List.of(items), expectedReturnAt, note);
    }

    private static ShootingItemWDto item(UUID articleId, String quantity) {
        return new ShootingItemWDto(articleId, new BigDecimal(quantity));
    }

    private static ArticleRDto article() {
        return new ArticleRDto(
                ARTICLE_ID,
                "ART-0031",
                "Gommage café 200 g",
                null,
                ArticleType.FINISHED,
                null,
                ArticleUnit.PIECE,
                null,
                null,
                BigDecimal.ZERO,
                null,
                true,
                NOW,
                NOW,
                0);
    }

    private static AuthenticatedUser user() {
        return new AuthenticatedUser(
                USER_ID,
                "miora@valimbavaka.mg",
                "Miora",
                "Andria",
                "SELLER",
                "Vendeuse",
                "hash",
                Set.of("shootings.create"),
                true,
                false,
                null);
    }
}
