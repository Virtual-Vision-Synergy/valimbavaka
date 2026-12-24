package org.vvs.valimbavaka.shared.text;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Numbers as the shop writes them, for the messages and the journal (JR-10): a plain space between thousands, so that
 * the journal stays searchable, and a decimal comma.
 */
public final class FrenchNumbers {

    private FrenchNumbers() {}

    /** Amount in ariary: {@code 17 000 Ar}, {@code 3 120,50 Ar}. */
    public static String ariary(BigDecimal amount) {
        return amount(amount) + " Ar";
    }

    /** Amount without its currency; the cents are written only when there are some. */
    public static String amount(BigDecimal amount) {
        var rounded = amount.setScale(2, RoundingMode.HALF_UP);
        return format(rounded, rounded.stripTrailingZeros().scale() > 0 ? "#,##0.00" : "#,##0");
    }

    /** Quantity or rate, without useless zeros: {@code 12}, {@code 1,965}, {@code -0,5}. */
    public static String number(BigDecimal value) {
        return format(value, "#,##0.######");
    }

    /** {@link DecimalFormat} is not thread-safe: one per call. */
    private static String format(BigDecimal value, String pattern) {
        var symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        symbols.setMinusSign('-');
        return new DecimalFormat(pattern, symbols).format(value);
    }
}
