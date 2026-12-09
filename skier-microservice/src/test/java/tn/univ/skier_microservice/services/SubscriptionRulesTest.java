package tn.univ.skier_microservice.services;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tn.univ.skier_microservice.clients.ResilientPaymentClient;
import tn.univ.skier_microservice.entities.Subscription;
import tn.univ.skier_microservice.entities.TypeSubscription;
import tn.univ.skier_microservice.repositories.ISkierRepository;
import tn.univ.skier_microservice.repositories.ISubscriptionRepository;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Règles des abonnements : dates de fin calculées et validations. Aucun Spring ni base de données. */
class SubscriptionRulesTest {

    private final ISubscriptionRepository subscriptions = mock(ISubscriptionRepository.class);
    private final SubscriptionServicesImpl service = new SubscriptionServicesImpl(subscriptions,
            mock(ISkierRepository.class), mock(ResilientPaymentClient.class));

    private Subscription subscription(TypeSubscription type, LocalDate start, Float price) {
        Subscription s = new Subscription();
        s.setTypeSub(type);
        s.setStartDate(start);
        s.setPrice(price);
        return s;
    }

    @Test
    void monthlySubscriptionUsesCalendarMonthAtMonthEnd() {
        Subscription s = subscription(TypeSubscription.MONTHLY, LocalDate.of(2028, 1, 31), 50f);
        when(subscriptions.save(s)).thenReturn(s);
        assertEquals(LocalDate.of(2028, 2, 29), service.addSubscription(s).getEndDate());
    }

    @Test
    void annualAndSemesterSubscriptionsGetTheRightEndDate() {
        Subscription annual = subscription(TypeSubscription.ANNUAL, LocalDate.of(2027, 3, 10), 400f);
        when(subscriptions.save(annual)).thenReturn(annual);
        assertEquals(LocalDate.of(2028, 3, 10), service.addSubscription(annual).getEndDate());

        Subscription semester = subscription(TypeSubscription.SEMESTRIEL, LocalDate.of(2027, 3, 10), 220f);
        when(subscriptions.save(semester)).thenReturn(semester);
        assertEquals(LocalDate.of(2027, 9, 10), service.addSubscription(semester).getEndDate());
    }

    @Test
    void subscriptionRequiresTypeAndStartDate() {
        Subscription s = subscription(null, null, 10f);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> service.addSubscription(s)).getStatus());
        verify(subscriptions, never()).save(any());
    }

    @Test
    void negativePriceIsRejected() {
        Subscription s = subscription(TypeSubscription.MONTHLY, LocalDate.of(2027, 1, 1), -5f);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> service.addSubscription(s)).getStatus());
    }
}
