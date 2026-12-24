package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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

import org.vvs.valimbavaka.shared.domain.BaseEntity;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

/**
 * Sale of finished articles (VTE-01) on a sales channel, credited to a seller, within an opened business day. Prices
 * are frozen on the lines; the stock leaves the location of the channel through {@code SALE} movements referencing
 * the sale. A validated sale is never deleted: it is cancelled or reversed (JNL-02). The author who entered it is
 * {@code createdBy}.
 */
@Entity
@Table(name = "sales")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Sale extends BaseEntity {

    @Column(name = "number", nullable = false, updatable = false, length = 20)
    private String number;

    @Column(name = "business_day_id", nullable = false, updatable = false)
    private UUID businessDayId;

    @Column(name = "business_date", nullable = false, updatable = false)
    private LocalDate businessDate;

    @Column(name = "sales_channel_id", nullable = false, updatable = false)
    private UUID salesChannelId;

    @Column(name = "stock_location_id", nullable = false, updatable = false)
    private UUID stockLocationId;

    /** Seller credited with the sale; {@code null} only for a sale created by another feature without one. */
    @Column(name = "seller_id", updatable = false)
    private @Nullable UUID sellerId;

    /** Only method, or the one that took the rest of a shared payment: {@link #getPayments()} holds the amounts. */
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, updatable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OperationStatus status;

    /**
     * Business day of the credit note issued once the day of the sale was closed (FAC-04): the sale still counts on
     * its own day and is taken off the turnover of this one. {@code null} for any other sale.
     */
    @Column(name = "reversed_on")
    private @Nullable LocalDate reversedOn;

    /** {@code Idempotency-Key} of the request that entered the sale (VTE-12); {@code null} when it came without one. */
    @Column(name = "request_key", updatable = false)
    private @Nullable UUID requestKey;

    @Column(name = "subtotal", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal discountAmount;

    /** Part of the discount the administrator granted by hand (VTE-14). */
    @Column(name = "special_discount_amount", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal specialDiscountAmount;

    /** Promotion that gave the discount (PRO-02), {@code null} when the sale has none. */
    @Column(name = "promotion_id", updatable = false)
    private @Nullable UUID promotionId;

    @Column(name = "total", nullable = false, precision = 19, scale = 2)
    private BigDecimal total;

    @ElementCollection
    @CollectionTable(name = "sale_lines", joinColumns = @JoinColumn(name = "sale_id"))
    @OrderColumn(name = "line_number")
    private List<SaleLine> lines = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "sale_payments", joinColumns = @JoinColumn(name = "sale_id"))
    @OrderColumn(name = "line_number")
    @BatchSize(size = 100)
    private List<SalePayment> payments = new ArrayList<>();

    /** A validated sale without discount: the total equals the subtotal. */
    public static Sale record(String number, SaleHeader header, List<PricedSaleLine> lines) {
        return record(number, header, lines, SaleDiscount.NONE);
    }

    /**
     * A validated sale: subtotal = sum of the line totals, total = subtotal - discount. The discount decided by the
     * server (PRO-02) is rounded to 2 decimals and capped at the subtotal, so the total is never negative; without
     * a discount the promotion is forgotten.
     */
    public static Sale record(String number, SaleHeader header, List<PricedSaleLine> lines, SaleDiscount discount) {
        var sale = new Sale();
        sale.number = number;
        sale.businessDayId = header.businessDayId();
        sale.businessDate = header.businessDate();
        sale.salesChannelId = header.salesChannelId();
        sale.stockLocationId = header.stockLocationId();
        sale.sellerId = header.sellerId();
        sale.paymentMethod = header.paymentMethod();
        sale.status = OperationStatus.VALIDATED;
        lines.forEach(line -> sale.lines.add(SaleLine.of(line)));
        sale.requestKey = header.requestKey();
        sale.subtotal = sale.lines.stream().map(SaleLine::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        SaleAmounts.requireStorable(sale.subtotal);
        sale.discountAmount =
                discount.amount().setScale(2, RoundingMode.HALF_UP).min(sale.subtotal);
        sale.specialDiscountAmount = discount.special().setScale(2, RoundingMode.HALF_UP);
        sale.promotionId = sale.discountAmount.signum() > 0 ? discount.promotionId() : null;
        sale.total = sale.subtotal.subtract(sale.discountAmount);
        sale.payments.addAll(SalePayments.split(header.paymentMethod(), header.otherPayments(), sale.total));
        sale.spread(discount);
        return sale;
    }

    /** On the articles the promotion covers when it names them, otherwise on every line, by amount. */
    private void spread(SaleDiscount discount) {
        var shares = discount.shares();
        var weights = lines.stream()
                .map(line -> shares.isEmpty()
                        ? line.getLineTotal()
                        : shares.getOrDefault(line.getArticleId(), BigDecimal.ZERO))
                .toList();
        var parts = DiscountAllocation.split(discountAmount, weights);
        for (int i = 0; i < lines.size(); i++) {
            lines.get(i).discountBy(parts.get(i));
        }
    }

    /**
     * Purchase cost of the goods sold (margin, COM-02): sum of quantity × unit cost frozen on the lines, rounded half
     * up to 2 decimals. A line without cost takes the one given for its article; still unknown, it costs its net total:
     * it brings no margin and the cost is reported incomplete.
     */
    public SalePurchaseCost purchaseCost(Map<UUID, BigDecimal> knownCosts) {
        var cost = BigDecimal.ZERO;
        var incomplete = false;
        for (var line : lines) {
            var frozen = line.getUnitCost();
            var unitCost = frozen != null ? frozen : knownCosts.get(line.getArticleId());
            if (unitCost == null) {
                incomplete = true;
                cost = cost.add(line.getNetTotal());
            } else {
                cost = cost.add(unitCost.multiply(line.getQuantity()));
            }
        }
        return new SalePurchaseCost(cost.setScale(2, RoundingMode.HALF_UP), incomplete);
    }

    /** Hot cancellation (JNL-02, used by the undo of LIV-05): 409 unless the sale is still validated. */
    public void cancel() {
        status.ensureCanCancel();
        status = OperationStatus.CANCELLED;
    }

    /**
     * Reversal by a credit note after the day of the sale was closed (JNL-02, FAC-04): 409 unless the sale is still
     * validated.
     *
     * @param day opened business day of the credit note, after the day of the sale
     */
    public void reverse(LocalDate day) {
        status.ensureCanReverse();
        status = OperationStatus.REVERSED;
        reversedOn = day;
    }

    /** Lines in the order they were entered; they never change once recorded. */
    public List<SaleLine> getLines() {
        return Collections.unmodifiableList(lines);
    }

    /** What was paid with each method, the main one first; the amounts add up to the total (VTE-05). */
    public List<SalePayment> getPayments() {
        return Collections.unmodifiableList(payments);
    }
}
