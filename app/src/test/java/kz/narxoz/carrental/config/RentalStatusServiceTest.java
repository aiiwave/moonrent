package kz.narxoz.carrental.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import kz.narxoz.carrental.domain.CompositeRule;
import kz.narxoz.carrental.domain.DownstreamRejected;
import kz.narxoz.carrental.domain.DownstreamUnavailable;
import kz.narxoz.carrental.domain.InvalidTransition;
import kz.narxoz.carrental.domain.NotificationPort;
import kz.narxoz.carrental.domain.Rental;
import kz.narxoz.carrental.domain.RentalStatus;
import kz.narxoz.carrental.domain.TerminalStatusRule;
import kz.narxoz.carrental.domain.TransitionRule;
import kz.narxoz.carrental.persistence.RentalJdbc;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

class RentalStatusServiceTest {

    private final UUID id = UUID.randomUUID();
    private final Rental requested = new Rental(id, "RR-1", RentalStatus.REQUESTED, "Toyota Camry");
    private final Rental approved = new Rental(id, "RR-1", RentalStatus.APPROVED, "Toyota Camry");

    private final RentalJdbc rentals = mock(RentalJdbc.class);
    private final NotificationPort client = mock(NotificationPort.class);
    private final RentalStatusService service = new RentalStatusService(
            rentals,
            new CompositeRule(List.of(new TerminalStatusRule(), new TransitionRule())),
            client,
            mock(PlatformTransactionManager.class));

    private void rowIsRequested() {
        when(rentals.findById(id)).thenReturn(Optional.of(requested), Optional.of(approved));
        when(rentals.updateStatusIfCurrent(id, RentalStatus.REQUESTED, RentalStatus.APPROVED)).thenReturn(1);
    }

    @Test
    void approveCommitsThenCallsTheClientOnce() {
        rowIsRequested();
        Rental result = service.approve(id, "manager");
        assertEquals(RentalStatus.APPROVED, result.status());
        verify(rentals).updateStatusIfCurrent(id, RentalStatus.REQUESTED, RentalStatus.APPROVED);
        verify(client, times(1)).statusChanged(id, RentalStatus.APPROVED);
    }

    @Test
    void downstreamTimeoutKeepsTheNewStatusAndReturnsSuccess() {
        rowIsRequested();
        doThrow(new DownstreamUnavailable("downstream 503")).when(client).statusChanged(any(), any());
        Rental result = service.approve(id, "manager");
        assertEquals(RentalStatus.APPROVED, result.status());

        verify(rentals).updateStatusIfCurrent(id, RentalStatus.REQUESTED, RentalStatus.APPROVED);
        verify(rentals, never()).updateStatusIfCurrent(eq(id), eq(RentalStatus.APPROVED), any());
    }

    @Test
    void downstream400KeepsTheNewStatusAndReturnsSuccess() {
        rowIsRequested();
        doThrow(new DownstreamRejected("downstream 400")).when(client).statusChanged(any(), any());
        Rental result = service.approve(id, "manager");
        assertEquals(RentalStatus.APPROVED, result.status());
        verify(rentals, never()).updateStatusIfCurrent(eq(id), eq(RentalStatus.APPROVED), any());
    }

    @Test
    void secondApproveOfTheSameTransitionDoesNotCallTheClientAgain() {
        rowIsRequested();
        service.approve(id, "manager");
        assertThrows(InvalidTransition.class, () -> service.approve(id, "manager"));
        verify(client, times(1)).statusChanged(id, RentalStatus.APPROVED);
    }

    @Test
    void lostRaceDoesNotCallTheClient() {
        when(rentals.findById(id)).thenReturn(Optional.of(requested));
        when(rentals.updateStatusIfCurrent(id, RentalStatus.REQUESTED, RentalStatus.APPROVED)).thenReturn(0);
        assertThrows(InvalidTransition.class, () -> service.approve(id, "manager"));
        verify(client, never()).statusChanged(any(), any());
    }

    @Test
    void forbiddenMoveChangesNothingAndDoesNotCallTheClient() {
        Rental rented = new Rental(id, "RR-1", RentalStatus.RENTED, "Toyota Camry");
        when(rentals.findById(id)).thenReturn(Optional.of(rented));
        assertThrows(InvalidTransition.class, () -> service.approve(id, "manager"));
        verify(rentals, never()).updateStatusIfCurrent(any(), any(), any());
        verify(client, never()).statusChanged(any(), any());
    }
}
