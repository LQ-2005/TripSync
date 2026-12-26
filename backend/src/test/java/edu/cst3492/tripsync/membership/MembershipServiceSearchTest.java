package edu.cst3492.tripsync.membership;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.trip.TripEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MembershipServiceSearchTest {

    private EntityManager em;
    private AccessGuard access;
    private TypedQuery<AccountEntity> accountQuery;
    private MembershipService service;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() throws Exception {
        em = mock(EntityManager.class);
        access = mock(AccessGuard.class);

        TripEntity trip = new TripEntity();
        trip.id = 7L;
        trip.organiser = 1L;
        trip.deleted = false;
        when(em.find(TripEntity.class, 7L)).thenReturn(trip);
        when(access.findActiveMembership(7L, 1L)).thenReturn(mock(MembershipEntity.class));

        TypedQuery<MembershipEntity> membershipQuery = mock(TypedQuery.class);
        when(membershipQuery.setParameter(anyString(), any())).thenReturn(membershipQuery);
        when(membershipQuery.getResultList()).thenReturn(List.of());
        when(em.createQuery(anyString(), eq(MembershipEntity.class))).thenReturn(membershipQuery);

        accountQuery = mock(TypedQuery.class);
        when(accountQuery.setParameter(anyString(), any())).thenReturn(accountQuery);
        when(accountQuery.setMaxResults(anyInt())).thenReturn(accountQuery);
        when(accountQuery.getResultList()).thenReturn(List.of());
        when(em.createQuery(anyString(), eq(AccountEntity.class))).thenReturn(accountQuery);

        service = new MembershipService();
        set(service, "em", em);
        set(service, "access", access);
    }

    @Test
    void singleCharacterMatchesOnlyExactDisplayName() {
        service.suggestAccounts(7L, 1L, " 王 ");

        ArgumentCaptor<String> jpql = ArgumentCaptor.forClass(String.class);
        verify(em).createQuery(jpql.capture(), eq(AccountEntity.class));
        String query = jpql.getValue();
        assertTrue(query.contains("lower(a.displayName) = :q"), query);
        assertFalse(query.contains("email"), query);
        verify(accountQuery).setParameter("q", "王");
    }

    @Test
    void longerQueryKeepsDisplayNameOrEmailSubstringSearch() {
        service.suggestAccounts(7L, 1L, "Wang");

        ArgumentCaptor<String> jpql = ArgumentCaptor.forClass(String.class);
        verify(em).createQuery(jpql.capture(), eq(AccountEntity.class));
        String query = jpql.getValue();
        assertTrue(query.contains("lower(a.displayName) like :q"), query);
        assertTrue(query.contains("lower(a.email) like :q"), query);
        verify(accountQuery).setParameter("q", "%wang%");
    }

    @Test
    void blankQueryReturnsNothingWithoutSearching() {
        List<MembershipService.Suggestion> result = service.suggestAccounts(7L, 1L, "   ");

        assertTrue(result.isEmpty());
        verify(em, never()).createQuery(anyString(), eq(AccountEntity.class));
    }

    @Test
    void singleCharacterResultMasksEmail() {
        AccountEntity match = new AccountEntity();
        match.id = 5L;
        match.displayName = "王";
        match.email = "wang@example.com";
        when(accountQuery.getResultList()).thenReturn(List.of(match));

        List<MembershipService.Suggestion> result = service.suggestAccounts(7L, 1L, "王");

        assertEquals(1, result.size());
        assertEquals("王", result.get(0).name());
        assertFalse("wang@example.com".equals(result.get(0).email()));
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
