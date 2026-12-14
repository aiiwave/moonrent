package kz.narxoz.carrental.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PriceCalculatorTest {

    private static final LocalDate DAY = LocalDate.of(2027, 3, 10);
    private final PriceCalculator calculator = new PriceCalculator();

    private static BookingPeriod days(int n) {
        return new BookingPeriod(DAY, DAY.plusDays(n));
    }

    @ParameterizedTest
    @CsvSource({
            "1,  0",
            "2,  0",
            "3,  5",
            "6,  5",
            "7,  10",
            "13, 10",
            "14, 15",
            "30, 15"
    })
    void discountGrowsWithTheLengthOfTheRental(int days, int percent) {
        assertEquals(percent, calculator.quote(BigDecimal.valueOf(20000), days(days), false, false).discountPercent());
    }

    @Test
    void oneDayHasNoDiscountAndNoExtras() {
        PriceQuote quote = calculator.quote(BigDecimal.valueOf(20000), days(1), false, false);
        assertEquals(BigDecimal.valueOf(20000), quote.base());
        assertEquals(BigDecimal.valueOf(20000), quote.total());
    }

    @Test
    void threeDaysGetFivePercentOff() {
        PriceQuote quote = calculator.quote(BigDecimal.valueOf(20000), days(3), false, false);
        assertEquals(BigDecimal.valueOf(60000), quote.base());
        assertEquals(new BigDecimal("3000"), quote.discount());
        assertEquals(new BigDecimal("57000"), quote.total());
    }

    @Test
    void extrasAreChargedPerDayAndAreNotDiscounted() {
        PriceQuote quote = calculator.quote(BigDecimal.valueOf(20000), days(3), true, true);
        assertEquals(BigDecimal.valueOf(7500), quote.extras());
        assertEquals(new BigDecimal("64500"), quote.total());
    }
}
