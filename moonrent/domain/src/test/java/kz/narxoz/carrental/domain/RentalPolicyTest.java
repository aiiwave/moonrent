package kz.narxoz.carrental.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RentalPolicyTest {

    private final RentalPolicy policy = new RentalPolicy();

    @ParameterizedTest
    @CsvSource({
            "REQUESTED, APPROVED,  true",
            "APPROVED,  RENTED,    true",
            "REQUESTED, REJECTED,  true",
            "REQUESTED, CANCELLED, true",
            "APPROVED,  CANCELLED, true",
            "REQUESTED, RENTED,    false",
            "APPROVED,  REJECTED,  false",
            "RENTED,    REQUESTED, false",
            "REJECTED,  APPROVED,  false",
            "CANCELLED, REQUESTED, false"
    })
    void statusTable(RentalStatus from, RentalStatus to, boolean allowed) {
        if (allowed) {
            assertEquals(to, policy.move(from, to));
        } else {
            assertThrows(IllegalStateException.class, () -> policy.move(from, to));
        }
    }

    @Test
    void statusParsesFromText() {
        assertEquals(RentalStatus.APPROVED, RentalStatus.parse("approved"));
        assertThrows(IllegalArgumentException.class, () -> RentalStatus.parse("LOST"));
        assertThrows(IllegalArgumentException.class, () -> RentalStatus.parse(null));
    }

    @Test
    void statusHasFiveVariantsAndThreeAreFinal() {
        assertEquals(5, RentalStatus.all().size());
        assertEquals(3, RentalStatus.all().stream().filter(RentalStatus::isFinal).count());
    }

    @Test
    void nullIdThrows() {
        assertThrows(IllegalArgumentException.class, () -> new RentalId(null));
    }

    @Test
    void blankIdThrows() {
        assertThrows(IllegalArgumentException.class, () -> new RentalId("  "));
    }
}
