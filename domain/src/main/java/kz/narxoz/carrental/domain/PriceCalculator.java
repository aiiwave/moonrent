package kz.narxoz.carrental.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class PriceCalculator {

    public static final BigDecimal CHILD_SEAT_PER_DAY = BigDecimal.valueOf(1500);
    public static final BigDecimal GPS_PER_DAY = BigDecimal.valueOf(1000);

    public PriceQuote quote(BigDecimal pricePerDay, BookingPeriod period, boolean childSeat, boolean gps) {
        long days = period.days();
        BigDecimal base = pricePerDay.multiply(BigDecimal.valueOf(days));
        int percent = discountPercent(days);
        BigDecimal discount = base.multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
        BigDecimal perDayExtras = BigDecimal.ZERO;
        if (childSeat) {
            perDayExtras = perDayExtras.add(CHILD_SEAT_PER_DAY);
        }
        if (gps) {
            perDayExtras = perDayExtras.add(GPS_PER_DAY);
        }
        BigDecimal extras = perDayExtras.multiply(BigDecimal.valueOf(days));
        BigDecimal total = base.subtract(discount).add(extras);
        return new PriceQuote(days, base, percent, discount, extras, total);
    }

    static int discountPercent(long days) {
        if (days >= 14) {
            return 15;
        }
        if (days >= 7) {
            return 10;
        }
        if (days >= 3) {
            return 5;
        }
        return 0;
    }
}
