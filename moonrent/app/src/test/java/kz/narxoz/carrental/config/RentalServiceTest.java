package kz.narxoz.carrental.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.domain.CompositeRule;
import kz.narxoz.carrental.domain.NotificationPort;
import kz.narxoz.carrental.domain.RentalStatus;
import kz.narxoz.carrental.domain.TerminalStatusRule;
import kz.narxoz.carrental.domain.TransitionRule;
import org.junit.jupiter.api.Test;

class RentalServiceTest {

    private final NotificationPort port = mock(NotificationPort.class);
    private final RentalService service = new RentalService(
            new CompositeRule(List.of(new TerminalStatusRule(), new TransitionRule())), port);
    private final UUID id = UUID.randomUUID();

    @Test
    void allowedMoveNotifiesCustomer() {
        assertEquals(RentalStatus.APPROVED,
                service.move(id, RentalStatus.REQUESTED, RentalStatus.APPROVED));
        verify(port).statusChanged(id, RentalStatus.APPROVED);
    }

    @Test
    void forbiddenMoveDoesNotNotify() {
        assertThrows(IllegalStateException.class,
                () -> service.move(id, RentalStatus.REQUESTED, RentalStatus.RENTED));
        verify(port, never()).statusChanged(id, RentalStatus.RENTED);
    }
}
