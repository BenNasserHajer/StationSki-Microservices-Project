package tn.univ.skier_microservice.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import tn.univ.skier_microservice.clients.ResilientPaymentClient;
import tn.univ.skier_microservice.entities.*;
import tn.univ.skier_microservice.repositories.*;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionServicesTest {
    @Mock private ISubscriptionRepository subscriptions;
    @Mock private ISkierRepository skiers;
    @Mock private ResilientPaymentClient paymentClient;
    @InjectMocks private SubscriptionServicesImpl service;

    @Test
    void shouldUpdateSubscriptionWithoutPaymentHistory() {
        Subscription current = subscription(1L);
        Subscription input = subscription(1L);
        input.setStartDate(LocalDate.of(2028, 2, 1));
        when(subscriptions.lockById(1L)).thenReturn(Optional.of(current));
        when(paymentClient.bySubscription(1L)).thenReturn(Collections.emptyList());
        when(subscriptions.save(current)).thenReturn(current);

        assertSame(current, service.updateSubscription(input));
        assertEquals(LocalDate.of(2028, 2, 1), current.getStartDate());
        assertEquals(LocalDate.of(2028, 3, 1), current.getEndDate());
    }

    @Test
    void shouldRejectUpdateForInvalidIdMissingRecordOrPaymentHistory() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.updateSubscription(subscription(0L))).getStatus());
        when(subscriptions.lockById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.updateSubscription(subscription(2L))).getStatus());

        when(subscriptions.lockById(1L)).thenReturn(Optional.of(subscription(1L)));
        when(paymentClient.bySubscription(1L)).thenReturn(List.of(Map.of("id", 1)));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.updateSubscription(subscription(1L))).getStatus());
    }

    @Test
    void shouldRetrieveSubscriptionByIdAndType() {
        Subscription expected = subscription(1L);
        when(subscriptions.findById(1L)).thenReturn(Optional.of(expected));
        when(subscriptions.findByTypeSubOrderByStartDateAsc(TypeSubscription.MONTHLY)).thenReturn(Set.of(expected));

        assertSame(expected, service.retrieveSubscriptionById(1L));
        assertEquals(Set.of(expected), service.getSubscriptionByType(TypeSubscription.MONTHLY));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.retrieveSubscriptionById(0L)).getStatus());
        when(subscriptions.findById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.retrieveSubscriptionById(2L)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.getSubscriptionByType(null)).getStatus());
    }

    @Test
    void shouldRetrieveSubscriptionsByInclusiveDateRange() {
        LocalDate start = LocalDate.of(2027, 1, 1);
        LocalDate end = start.plusDays(10);
        List<Subscription> expected = List.of(subscription(1L));
        when(subscriptions.getSubscriptionsByStartDateBetween(start, end)).thenReturn(expected);

        assertSame(expected, service.retrieveSubscriptionsByDates(start, end));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.retrieveSubscriptionsByDates(end, start)).getStatus());
    }

    @Test
    void shouldInspectExpiredSubscriptionsAndDeleteUnassignedSubscription() {
        Subscription unassigned = subscription(1L);
        Subscription assigned = subscription(2L);
        when(subscriptions.findDistinctOrderByEndDateAsc()).thenReturn(List.of(unassigned, assigned));
        when(skiers.findBySubscription(unassigned)).thenReturn(null);
        Skier skier = new Skier();
        skier.setFirstName("Amina");
        skier.setLastName("Test");
        when(skiers.findBySubscription(assigned)).thenReturn(skier);
        service.retrieveSubscriptions();

        when(subscriptions.lockById(1L)).thenReturn(Optional.of(unassigned));
        when(paymentClient.bySubscription(1L)).thenReturn(Collections.emptyList());
        when(skiers.findBySubscription(unassigned)).thenReturn(null);
        service.removeSubscription(1L);
        verify(subscriptions).delete(unassigned);

        when(subscriptions.lockById(2L)).thenReturn(Optional.of(assigned));
        when(paymentClient.bySubscription(2L)).thenReturn(Collections.emptyList());
        when(skiers.findBySubscription(assigned)).thenReturn(skier);
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.removeSubscription(2L)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.removeSubscription(0L)).getStatus());
    }

    @Test
    void shouldCalculateUpcomingActiveAndExpiredStatuses() {
        Subscription subscription = subscription(1L);
        when(subscriptions.findById(1L)).thenReturn(Optional.of(subscription));

        assertEquals("UPCOMING", service.status(1L, LocalDate.of(2026, 12, 31)));
        assertEquals("ACTIVE", service.status(1L, LocalDate.of(2027, 1, 1)));
        assertEquals("EXPIRED", service.status(1L, LocalDate.of(2027, 2, 1)));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.status(1L, null)).getStatus());

        subscription.setEndDate(null);
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(BusinessException.class, () -> service.status(1L, LocalDate.now())).getStatus());
    }

    private static Subscription subscription(Long id) {
        Subscription subscription = new Subscription();
        subscription.setNumSub(id);
        subscription.setTypeSub(TypeSubscription.MONTHLY);
        subscription.setStartDate(LocalDate.of(2027, 1, 1));
        subscription.setEndDate(LocalDate.of(2027, 2, 1));
        subscription.setPrice(50f);
        return subscription;
    }
}
