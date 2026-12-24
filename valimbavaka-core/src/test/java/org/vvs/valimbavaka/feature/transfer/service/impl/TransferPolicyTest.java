package org.vvs.valimbavaka.feature.transfer.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.domain.ArticleType;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.transfer.domain.TransferCommand;
import org.vvs.valimbavaka.feature.transfer.domain.TransferLineCommand;
import org.vvs.valimbavaka.feature.transfer.domain.TransferOrigin;
import org.vvs.valimbavaka.shared.dto.PageResponse;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TransferPolicyTest {

    private static final UUID STORE = UUID.randomUUID();
    private static final UUID WAREHOUSE = UUID.randomUUID();

    @Mock
    private ReferentialService referentialService;

    @Mock
    private ArticleService articleService;

    private TransferPolicy sut;

    @BeforeEach
    void setUp() {
        sut = new TransferPolicy(referentialService, articleService);
        var locations = List.of(
                new StockLocationRDto(STORE, "STORE", "Boutique"),
                new StockLocationRDto(WAREHOUSE, "WAREHOUSE", "Entrepôt"));
        when(referentialService.getStockLocations(any())).thenReturn(new PageResponse<>(locations, 1, 100, 2, 1));
        lenient().when(articleService.getArticlesByIds(any())).thenAnswer(call -> {
            Collection<UUID> ids = call.getArgument(0);
            return ids.stream().map(TransferPolicyTest::article).toList();
        });
    }

    @Test
    void check_validReturn_returnsTheRouteOfTheJournal() {
        assertThat(sut.check(command(STORE, WAREHOUSE, line("3")))).isEqualTo("Boutique → Entrepôt");
    }

    @Test
    void check_manualTransferToTheWarehouse_needsTheReturnPermission() {
        // Arrange
        var lines = List.of(line("3"));
        var toWarehouse = new TransferCommand(TransferOrigin.MANUAL, STORE, WAREHOUSE, lines, null);
        var toStore = new TransferCommand(TransferOrigin.MANUAL, WAREHOUSE, STORE, lines, null);

        // Act + Assert : la vendeuse, puis l'administrateur
        signInWith("transfers.create");
        assertThatThrownBy(() -> sut.check(toWarehouse)).isInstanceOf(AccessDeniedException.class);
        assertThat(sut.check(toStore)).isEqualTo("Entrepôt → Boutique");
        signInWith("transfers.return");
        assertThat(sut.check(toWarehouse)).isEqualTo("Boutique → Entrepôt");
    }

    @Test
    void check_fractionOfAPiece_throwsBusinessException() {
        // Arrange
        var command = command(STORE, WAREHOUSE, line("0.5"));

        // Act + Assert
        assertThatThrownBy(() -> sut.check(command))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ART-0001");
    }

    @Test
    void check_fractionOfAWeighedArticle_isAccepted() {
        // Arrange
        var line = line("0.5");
        when(articleService.getArticlesByIds(Set.of(line.articleId())))
                .thenReturn(List.of(article(line.articleId(), ArticleUnit.KILOGRAM)));

        // Act + Assert
        assertThatCode(() -> sut.check(command(STORE, WAREHOUSE, line))).doesNotThrowAnyException();
    }

    private static void signInWith(String permission) {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("compte", null, permission));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void check_sameOriginAndDestination_throwsBusinessException() {
        assertThatThrownBy(() -> sut.check(command(STORE, STORE, line("1"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("différentes");
    }

    @Test
    void check_unknownOrInactiveLocation_throwsBusinessException() {
        assertThatThrownBy(() -> sut.check(command(UUID.randomUUID(), WAREHOUSE, line("1"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("inconnu ou inactif");
    }

    @Test
    void check_noLine_throwsBusinessException() {
        assertThatThrownBy(() -> sut.check(command(STORE, WAREHOUSE)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("de 1 à 100 lignes");
    }

    @Test
    void check_101Lines_throwsBusinessException() {
        var lines = new ArrayList<TransferLineCommand>();
        for (var i = 0; i <= TransferPolicy.MAX_LINES; i++) {
            lines.add(line("1"));
        }
        var command = new TransferCommand(TransferOrigin.MORNING, STORE, WAREHOUSE, lines, null);

        assertThatThrownBy(() -> sut.check(command)).isInstanceOf(BusinessException.class);
    }

    @Test
    void check_sameArticleTwice_throwsBusinessException() {
        var articleId = UUID.randomUUID();
        var command = command(
                STORE,
                WAREHOUSE,
                new TransferLineCommand(articleId, BigDecimal.ONE),
                new TransferLineCommand(articleId, BigDecimal.TEN));

        assertThatThrownBy(() -> sut.check(command))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("qu'une fois");
    }

    @Test
    void check_negativeQuantityThroughThePort_throwsBusinessException() {
        assertThatThrownBy(() -> sut.check(command(STORE, WAREHOUSE, line("-1"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("supérieure à zéro");
    }

    @Test
    void check_unknownArticle_throwsNotFoundNamingIt() {
        var known = line("1");
        var unknown = line("1");
        when(articleService.getArticlesByIds(Set.of(known.articleId(), unknown.articleId())))
                .thenReturn(List.of(article(known.articleId())));

        assertThatThrownBy(() -> sut.check(command(STORE, WAREHOUSE, known, unknown)))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(unknown.articleId().toString());
    }

    private static ArticleRDto article(UUID id) {
        return article(id, ArticleUnit.PIECE);
    }

    private static ArticleRDto article(UUID id, ArticleUnit unit) {
        return new ArticleRDto(
                id,
                "ART-0001",
                "Savon noir 100 g",
                null,
                ArticleType.FINISHED,
                null,
                unit,
                null,
                null,
                BigDecimal.ZERO,
                null,
                true,
                Instant.EPOCH,
                Instant.EPOCH,
                0);
    }

    private static TransferCommand command(UUID from, UUID to, TransferLineCommand... lines) {
        return new TransferCommand(TransferOrigin.RETURN, from, to, List.of(lines), null);
    }

    private static TransferLineCommand line(String quantity) {
        return new TransferLineCommand(UUID.randomUUID(), new BigDecimal(quantity));
    }
}
