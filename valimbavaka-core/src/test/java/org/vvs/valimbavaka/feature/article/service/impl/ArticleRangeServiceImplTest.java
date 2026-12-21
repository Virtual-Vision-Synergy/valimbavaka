package org.vvs.valimbavaka.feature.article.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.domain.Article;
import org.vvs.valimbavaka.feature.article.domain.ArticleDetails;
import org.vvs.valimbavaka.feature.article.domain.ArticleType;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.article.dto.ArticleRangeChangeRDto;
import org.vvs.valimbavaka.feature.article.dto.ArticleRangeChangeWDto;
import org.vvs.valimbavaka.feature.article.dto.ArticleRangeCountRDto;
import org.vvs.valimbavaka.feature.article.repository.ArticleRangeCount;
import org.vvs.valimbavaka.feature.article.repository.ArticleRepository;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;

/** ART-05: range of a selection of articles, all or nothing; PRO-01: number of products per range. */
@ExtendWith(MockitoExtension.class)
class ArticleRangeServiceImplTest {

    private static final UUID BOTANIKA = UUID.randomUUID();
    private static final UUID ZEZIKA = UUID.randomUUID();

    @Mock
    private ArticleRepository articleRepository;

    @Mock
    private ReferentialService referentialService;

    @Mock
    private JournalService journalService;

    private ArticleRangeServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new ArticleRangeServiceImpl(articleRepository, referentialService, journalService);
    }

    @Test
    void changeRange_oneArticleAlreadyThere_movesTheOtherAndTracesOnlyIt() {
        // Arrange
        var soap = article("ART-0001", ArticleType.FINISHED, BOTANIKA);
        var scrub = article("ART-0002", ArticleType.FINISHED, ZEZIKA);
        when(referentialService.isActiveProductRange(ZEZIKA)).thenReturn(true);
        when(articleRepository.findByIdIn(Set.of(soap.getId(), scrub.getId()))).thenReturn(List.of(soap, scrub));

        // Act
        var result = sut.changeRange(request(ZEZIKA, soap.getId(), scrub.getId(), soap.getId()));

        // Assert
        assertThat(result).isEqualTo(new ArticleRangeChangeRDto(1, 1));
        assertThat(soap.getRangeId()).isEqualTo(ZEZIKA);
        var description = "Changement de gamme de l'article ART-0001 · Article ART-0001";
        verify(journalService).record(JournalAction.UPDATE, "ARTICLE", soap.getId(), description);
        verifyNoMoreInteractions(journalService);
    }

    @Test
    void changeRange_unknownRange_throwsBusinessExceptionBeforeReadingTheArticles() {
        // Arrange
        when(referentialService.isActiveProductRange(ZEZIKA)).thenReturn(false);

        // Act + Assert
        assertThatThrownBy(() -> sut.changeRange(request(ZEZIKA, UUID.randomUUID())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Gamme introuvable");
        verifyNoInteractions(articleRepository, journalService);
    }

    @Test
    void changeRange_oneUnknownArticle_throwsNotFoundAndMovesNothing() {
        // Arrange
        var soap = article("ART-0001", ArticleType.FINISHED, BOTANIKA);
        var unknown = UUID.randomUUID();
        when(referentialService.isActiveProductRange(ZEZIKA)).thenReturn(true);
        when(articleRepository.findByIdIn(Set.of(soap.getId(), unknown))).thenReturn(List.of(soap));

        // Act + Assert
        assertThatThrownBy(() -> sut.changeRange(request(ZEZIKA, soap.getId(), unknown)))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(unknown.toString());
        assertThat(soap.getRangeId()).isEqualTo(BOTANIKA);
        verifyNoInteractions(journalService);
    }

    @Test
    void changeRange_rawMaterialInTheSelection_namesItAndMovesNothing() {
        // Arrange
        var soap = article("ART-0001", ArticleType.FINISHED, BOTANIKA);
        var shea = article("ART-0003", ArticleType.RAW_MATERIAL, null);
        when(referentialService.isActiveProductRange(ZEZIKA)).thenReturn(true);
        when(articleRepository.findByIdIn(Set.of(soap.getId(), shea.getId()))).thenReturn(List.of(soap, shea));

        // Act + Assert
        assertThatThrownBy(() -> sut.changeRange(request(ZEZIKA, soap.getId(), shea.getId())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ART-0003");
        assertThat(soap.getRangeId()).isEqualTo(BOTANIKA);
        verifyNoInteractions(journalService);
    }

    @Test
    void getSellableCounts_productsWithAndWithoutRange_countsAllInTheTotal() {
        // Arrange
        when(articleRepository.countActiveByRange(ArticleType.FINISHED))
                .thenReturn(List.of(new ArticleRangeCount(BOTANIKA, 4), new ArticleRangeCount(null, 1)));

        // Act
        var result = sut.getSellableCounts();

        // Assert
        assertThat(result.total()).isEqualTo(5);
        assertThat(result.ranges()).containsExactly(new ArticleRangeCountRDto(BOTANIKA, 4));
    }

    private static ArticleRangeChangeWDto request(UUID rangeId, UUID... articleIds) {
        return new ArticleRangeChangeWDto(List.of(articleIds), rangeId);
    }

    private static Article article(String code, ArticleType type, UUID rangeId) {
        var details = new ArticleDetails(
                "Article " + code,
                null,
                type,
                rangeId,
                ArticleUnit.PIECE,
                null,
                new BigDecimal("8500"),
                BigDecimal.TEN,
                null);
        var article = Article.create(code, details);
        ReflectionTestUtils.setField(article, "id", UUID.randomUUID());
        return article;
    }
}
