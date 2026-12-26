package edu.cst3492.tripsync.itinerary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Idempotency;
import edu.cst3492.tripsync.shared.TripWriteGuard;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripState;
import jakarta.persistence.EntityManager;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ItineraryServiceReplayTest {

    private EntityManager em;
    private TripWriteGuard guard;
    private AccessGuard access;
    private Idempotency idempotency;
    private ItineraryService service;
    private TripEntity trip;

    @BeforeEach
    void setUp() throws Exception {
        em = mock(EntityManager.class);
        guard = mock(TripWriteGuard.class);
        access = mock(AccessGuard.class);
        idempotency = mock(Idempotency.class);

        trip = new TripEntity();
        trip.id = 7L;
        trip.state = TripState.SCHEDULING;
        trip.startDay = LocalDate.of(2027, 6, 4);
        trip.endDay = LocalDate.of(2027, 6, 6);

        when(access.findActiveMembership(7L, 3L)).thenReturn(mock(MembershipEntity.class));
        when(idempotency.replay(eq(3L), eq("addItem"), eq("add-1"), eq("fp-1"))).thenReturn("42");

        doAnswer(invocation -> {
            Function<TripEntity, Object> command = invocation.getArgument(1);
            return command.apply(trip);
        }).when(guard).inTrip(eq(7L), any());

        service = new ItineraryService();
        set(service, "em", em);
        set(service, "guard", guard);
        set(service, "access", access);
        set(service, "idempotency", idempotency);
    }

    @Test
    void replayOfDeletedItemIsNotFoundInsteadOfNpe() {
        when(em.find(OccurrenceEntity.class, 42L)).thenReturn(null);

        ApiException error = assertThrows(ApiException.class, () -> service.add(
                7L, 3L, new ItineraryService.SlotInput(9L, null, null, null, List.of()), "add-1", "fp-1"));

        assertEquals(404, error.status());
        assertEquals("ITEM_NOT_FOUND", error.code());
    }

    @Test
    void replayOfExistingItemStillReturnsIt() {
        OccurrenceEntity existing = new OccurrenceEntity();
        existing.id = 42L;
        existing.tripId = 7L;
        when(em.find(OccurrenceEntity.class, 42L)).thenReturn(existing);

        OccurrenceEntity replayed = service.add(
                7L, 3L, new ItineraryService.SlotInput(9L, null, null, null, List.of()), "add-1", "fp-1");

        assertSame(existing, replayed);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
