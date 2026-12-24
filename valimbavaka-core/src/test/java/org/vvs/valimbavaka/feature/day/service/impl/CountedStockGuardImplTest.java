package org.vvs.valimbavaka.feature.day.service.impl;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.day.domain.BusinessDay;
import org.vvs.valimbavaka.feature.day.repository.BusinessDayRepository;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

@ExtendWith(MockitoExtension.class)
class CountedStockGuardImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 24);
    private static final StockLocationRDto WAREHOUSE = location("WAREHOUSE", "Entrepôt");
    private static final StockLocationRDto STORE = location("STORE", "Boutique");
    private static final String ADVICE = "enregistrez ce transfert demain";

    @Mock
    private BusinessDayRepository dayRepository;

    @Mock
    private DayOpeningPolicy policy;

    @Mock
    private ReferentialService referentialService;

    private CountedStockGuardImpl sut;

    @BeforeEach
    void setUp() {
        when(policy.today()).thenReturn(TODAY);
        sut = new CountedStockGuardImpl(dayRepository, policy, referentialService);
    }

    @Test
    void requireStillOpen_closedDayAndPointOfSale_throwsConflictSayingWhatToDo() {
        // Arrange
        givenClosedDay();

        // Act + Assert
        assertThatThrownBy(() -> sut.requireStillOpen(List.of(WAREHOUSE.id(), STORE.id()), ADVICE))
                .isInstanceOf(ConflictException.class)
                .hasMessage("La journée du 24/12/2026 est clôturée et le stock de l'emplacement Boutique est compté : "
                        + "enregistrez ce transfert demain.");
    }

    @Test
    void requireStillOpen_closedDayAndWarehouseOnly_passes() {
        // Arrange
        givenClosedDay();

        // Act + Assert
        assertThatCode(() -> sut.requireStillOpen(List.of(WAREHOUSE.id()), ADVICE))
                .doesNotThrowAnyException();
    }

    @Test
    void requireStillOpen_openDay_passesWithoutReadingTheLocations() {
        // Arrange
        when(dayRepository.findByBusinessDateForShare(TODAY)).thenReturn(Optional.of(BusinessDay.open(TODAY)));

        // Act
        sut.requireStillOpen(List.of(STORE.id()), ADVICE);

        // Assert
        verifyNoInteractions(referentialService);
    }

    @Test
    void requireStillOpen_dayNotOpenedYet_passes() {
        // Arrange
        when(dayRepository.findByBusinessDateForShare(TODAY)).thenReturn(Optional.empty());

        // Act
        sut.requireStillOpen(List.of(STORE.id()), ADVICE);

        // Assert
        verifyNoInteractions(referentialService);
    }

    private void givenClosedDay() {
        var day = BusinessDay.open(TODAY);
        day.close();
        when(dayRepository.findByBusinessDateForShare(TODAY)).thenReturn(Optional.of(day));
        when(referentialService.getStockLocations(new PageQuery(1, 100, null, "code", null)))
                .thenReturn(new PageResponse<>(List.of(STORE, WAREHOUSE), 1, 100, 2, 1));
    }

    private static StockLocationRDto location(String code, String label) {
        return new StockLocationRDto(UUID.randomUUID(), code, label);
    }
}
