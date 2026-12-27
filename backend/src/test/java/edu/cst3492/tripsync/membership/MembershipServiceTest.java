package edu.cst3492.tripsync.membership;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.trip.TripEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MembershipServiceTest {
    @Mock EntityManager em;
    @Mock AccessGuard access;
    @Mock(answer = Answers.RETURNS_SELF) TypedQuery<MembershipEntity> memberships;
    @Mock(answer = Answers.RETURNS_SELF) TypedQuery<AccountEntity> accounts;
    @InjectMocks MembershipService service;

    @BeforeEach
    void setUpOrganiser() {
        TripEntity trip = new TripEntity();
        trip.id = 1L;
        trip.organiser = 2L;
        when(em.find(TripEntity.class, 1L)).thenReturn(trip);
        when(access.findActiveMembership(1L, 2L)).thenReturn(new MembershipEntity());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "　"})
    void skipsBlankSearch(String input) {
        assertEquals(List.of(), service.suggestAccounts(1L, 2L, input));
        verify(em, never()).createQuery(anyString(), eq(AccountEntity.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"王", "A", "𠮷", "%", "_"})
    void singleCharacterMatchesOnlyTheFullDisplayName(String name) {
        when(em.createQuery(anyString(), eq(MembershipEntity.class))).thenReturn(memberships);
        when(em.createQuery(contains("lower(a.displayName) = :q"), eq(AccountEntity.class))).thenReturn(accounts);
        AccountEntity account = new AccountEntity();
        account.id = 3L;
        account.displayName = name;
        account.email = "alice@example.org";
        when(accounts.getResultList()).thenReturn(List.of(account));

        assertEquals(List.of(new MembershipService.Suggestion(3L, name, "a***@example.org")),
                service.suggestAccounts(1L, 2L, " " + name + " "));
        verify(accounts).setParameter("q", name.toLowerCase(java.util.Locale.ROOT));
        verify(em, never()).createQuery(contains("a.email"), eq(AccountEntity.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"王明", "al", "alice@example.org"})
    void longerInputSearchesBothNameAndEmail(String input) {
        when(em.createQuery(anyString(), eq(MembershipEntity.class))).thenReturn(memberships);
        when(em.createQuery(contains("lower(a.displayName) like :q or lower(a.email) like :q"),
                eq(AccountEntity.class))).thenReturn(accounts);

        service.suggestAccounts(1L, 2L, input);
        verify(accounts).setParameter("q", "%" + input + "%");
    }
}
