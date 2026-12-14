package kz.narxoz.carrental.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class BookingPeriodTest {

    private static final LocalDate DAY = LocalDate.of(2027, 3, 10);

    @Test
    void daysAreCountedBetweenTheDates() {
        assertEquals(3, new BookingPeriod(DAY, DAY.plusDays(3)).days());
    }

    @Test
    void endMustBeAfterStart() {
        assertThrows(InvalidBookingPeriod.class, () -> new BookingPeriod(DAY, DAY));
        assertThrows(InvalidBookingPeriod.class, () -> new BookingPeriod(DAY, DAY.minusDays(1)));
    }

    @Test
    void datesAreRequired() {
        assertThrows(InvalidBookingPeriod.class, () -> new BookingPeriod(null, DAY));
        assertThrows(InvalidBookingPeriod.class, () -> new BookingPeriod(DAY, null));
    }

    @Test
    void longerThanSixtyDaysIsRefused() {
        assertThrows(InvalidBookingPeriod.class, () -> new BookingPeriod(DAY, DAY.plusDays(61)));
        assertEquals(60, new BookingPeriod(DAY, DAY.plusDays(60)).days());
    }

    @Test
    void startInThePastIsRefused() {
        BookingPeriod period = new BookingPeriod(DAY, DAY.plusDays(2));
        assertThrows(InvalidBookingPeriod.class, () -> period.requireNotBefore(DAY.plusDays(1)));
        period.requireNotBefore(DAY);
    }
}
