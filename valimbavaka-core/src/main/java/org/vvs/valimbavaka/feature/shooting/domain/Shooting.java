package org.vvs.valimbavaka.feature.shooting.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.hibernate.annotations.BatchSize;
import org.jspecify.annotations.Nullable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.shared.domain.BaseEntity;

/**
 * Products taken out of a stock location for a photo shooting (SHO-01), so that they are not mistaken for losses.
 * A validated operation (JNL-02): never deleted; it ends when every product is returned, broken or
 * lost (SHO-02, SRV-05).
 */
@Entity
@Table(name = "shootings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Shooting extends BaseEntity {

    /** Server-assigned number, {@code SHO-0001}, never reused. */
    @Column(name = "number", nullable = false, updatable = false, length = 20)
    private String number;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "taken_by_name", nullable = false, updatable = false)
    private String takenByName;

    @Column(name = "expected_return_at", nullable = false)
    private Instant expectedReturnAt;

    @Column(name = "note")
    private @Nullable String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ShootingStatus status;

    /** Set once, by the return of the products (SHO-02). */
    @Column(name = "returned_at")
    private @Nullable Instant returnedAt;

    @Column(name = "returned_by_name")
    private @Nullable String returnedByName;

    @ElementCollection
    @CollectionTable(name = "shooting_items", joinColumns = @JoinColumn(name = "shooting_id"))
    @OrderColumn(name = "line_no")
    @BatchSize(size = 100)
    private List<ShootingItem> items = new ArrayList<>();

    public static Shooting open(String number, ShootingDraft draft) {
        var shooting = new Shooting();
        shooting.number = number;
        shooting.locationId = draft.locationId();
        shooting.takenByName = draft.takenByName();
        shooting.expectedReturnAt = draft.expectedReturnAt();
        shooting.note = draft.note();
        shooting.status = ShootingStatus.OUT;
        shooting.items.addAll(draft.items());
        return shooting;
    }

    /**
     * Records what became of some articles (SRV-05): 409 if everything already came back, 422 if an article is not part
     * of the exit or if more comes back than what is still out.
     */
    public void settle(List<ShootingSettlement> settlements) {
        ensureOut();
        for (var settlement : settlements) {
            items.stream()
                    .filter(item -> item.getArticleId().equals(settlement.articleId()))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException(
                            "Un article rendu ne fait pas partie de la sortie %s.".formatted(number)))
                    .settle(settlement);
        }
    }

    /** Nothing is out any more: every quantity was returned, broken or lost (SRV-05). */
    public boolean isSettled() {
        return items.stream().allMatch(item -> item.remaining().signum() == 0);
    }

    /**
     * End of the exit (SHO-02), once everything is settled: {@code RETURNED} is final (409 otherwise).
     *
     * @param returnedByName full name of the account that records the return
     */
    public void markReturned(Instant returnedAt, String returnedByName) {
        ensureOut();
        this.status = ShootingStatus.RETURNED;
        this.returnedAt = returnedAt;
        this.returnedByName = returnedByName;
    }

    private void ensureOut() {
        if (status != ShootingStatus.OUT) {
            throw new ConflictException("La sortie shooting %s est déjà réintégrée.".formatted(number));
        }
    }

    /** Still out after its expected return (shown as late, counted by SHO-03). */
    public boolean isLateAt(Instant now) {
        return status == ShootingStatus.OUT && expectedReturnAt.isBefore(now);
    }
}
