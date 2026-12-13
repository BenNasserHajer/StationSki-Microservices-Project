package tn.univ.skier_microservice.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import tn.univ.skier_microservice.clients.ResilientPaymentClient;
import tn.univ.skier_microservice.clients.ResilientRegistrationClient;
import tn.univ.skier_microservice.entities.*;
import tn.univ.skier_microservice.repositories.*;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SkierServicesTest {
    @Mock private ISkierRepository skiers;
    @Mock private IPisteRepository pistes;
    @Mock private ISubscriptionRepository subscriptions;
    @Mock private ISubscriptionServices subscriptionServices;
    @Mock private ResilientRegistrationClient registrationClient;
    @Mock private ResilientPaymentClient paymentClient;
    @InjectMocks private SkierServicesImpl service;

    @Test
    void shouldRetrieveAllAndAddSkier() {
        Skier skier = skier(null);
        when(skiers.findAll()).thenReturn(List.of(skier));
        when(skiers.save(skier)).thenReturn(skier);

        assertSame(skiers.findAll(), service.retrieveAllSkiers());
        assertSame(skier, service.addSkier(skier));
        assertNotNull(skier.getPistes());
        assertTrue(skier.getPistes().isEmpty());
    }

    @Test
    void shouldRejectInvalidSkierAndAssignedSubscription() {
        Skier invalid = skier(null);
        invalid.setCity(" ");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.addSkier(invalid)).getStatus());

        Skier withId = skier(1L);
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.addSkier(withId)).getStatus());

        Skier duplicateSubscription = skier(null);
        Subscription subscription = subscription(5L);
        duplicateSubscription.setSubscription(subscription);
        when(subscriptionServices.retrieveSubscriptionById(5L)).thenReturn(subscription);
        when(skiers.findBySubscription(subscription)).thenReturn(skier(8L));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.addSkier(duplicateSubscription)).getStatus());
    }

    @Test
    void shouldCreateNewSubscriptionWhenAddingSkier() {
        Skier skier = skier(null);
        Subscription input = subscription(null);
        Subscription saved = subscription(5L);
        skier.setSubscription(input);
        when(subscriptionServices.addSubscription(input)).thenReturn(saved);
        when(skiers.save(skier)).thenReturn(skier);

        assertSame(skier, service.addSkier(skier));
        assertSame(saved, skier.getSubscription());
        verify(subscriptionServices).addSubscription(input);
    }

    @Test
    void shouldAssignSubscriptionAndRejectMissingOrOwnedRecords() {
        Skier skier = skier(1L);
        Subscription subscription = subscription(5L);
        when(skiers.lockById(1L)).thenReturn(Optional.of(skier));
        when(subscriptions.lockById(5L)).thenReturn(Optional.of(subscription));
        when(skiers.findBySubscription(subscription)).thenReturn(null);
        when(skiers.save(skier)).thenReturn(skier);

        assertSame(skier, service.assignSkierToSubscription(1L, 5L));
        assertSame(subscription, skier.getSubscription());

        when(skiers.lockById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.assignSkierToSubscription(2L, 5L)).getStatus());
        when(skiers.lockById(1L)).thenReturn(Optional.of(skier));
        when(subscriptions.lockById(6L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.assignSkierToSubscription(1L, 6L)).getStatus());
        when(subscriptions.lockById(5L)).thenReturn(Optional.of(subscription));
        when(skiers.findBySubscription(subscription)).thenReturn(skier(7L));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.assignSkierToSubscription(1L, 5L)).getStatus());
    }

    @Test
    void shouldRemoveSkierOnlyWhenThereIsNoRemoteHistory() {
        Skier skier = skier(1L);
        when(skiers.findById(1L)).thenReturn(Optional.of(skier));
        when(registrationClient.bySkier(1L)).thenReturn(Collections.emptyList());
        when(paymentClient.bySkier(1L)).thenReturn(Collections.emptyList());

        service.removeSkier(1L);
        verify(skiers).delete(skier);

        when(registrationClient.bySkier(1L)).thenReturn(List.of(Map.of("id", 1)));
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(BusinessException.class, () -> service.removeSkier(1L)).getStatus());
    }

    @Test
    void shouldRetrieveSkierAndRejectInvalidOrMissingId() {
        Skier expected = skier(1L);
        when(skiers.findById(1L)).thenReturn(Optional.of(expected));
        assertSame(expected, service.retrieveSkier(1L));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.retrieveSkier(0L)).getStatus());
        when(skiers.findById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(BusinessException.class, () -> service.retrieveSkier(2L)).getStatus());
    }

    @Test
    void shouldAssignPisteAndRejectDuplicateOrMissingRecords() {
        Skier skier = skier(1L);
        Piste piste = new Piste();
        piste.setNumPiste(3L);
        when(skiers.lockById(1L)).thenReturn(Optional.of(skier));
        when(pistes.findById(3L)).thenReturn(Optional.of(piste));
        when(skiers.save(skier)).thenReturn(skier);

        assertSame(skier, service.assignSkierToPiste(1L, 3L));
        assertTrue(skier.getPistes().contains(piste));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.assignSkierToPiste(1L, 3L)).getStatus());

        when(skiers.lockById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.assignSkierToPiste(2L, 3L)).getStatus());
        when(skiers.lockById(1L)).thenReturn(Optional.of(skier));
        when(pistes.findById(4L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.assignSkierToPiste(1L, 4L)).getStatus());
    }

    @Test
    void shouldFilterBySubscriptionAndUpdatePersonalFields() {
        Skier skier = skier(1L);
        Page<Skier> page = Page.empty();
        when(skiers.findBySubscription_TypeSub(TypeSubscription.ANNUAL)).thenReturn(List.of(skier));
        when(skiers.search("Amina", "Tunis", PageRequest.of(0, 20))).thenReturn(page);
        when(skiers.lockById(1L)).thenReturn(Optional.of(skier));
        when(skiers.save(skier)).thenReturn(skier);

        assertEquals(List.of(skier), service.retrieveSkiersBySubscriptionType(TypeSubscription.ANNUAL));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.retrieveSkiersBySubscriptionType(null)).getStatus());
        assertSame(page, service.search("Amina", "Tunis", 0, 20));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.search("", "", 0, 101)).getStatus());

        Skier update = skier(1L);
        update.setFirstName("Lea");
        assertSame(skier, service.updateSkier(update));
        assertEquals("Lea", skier.getFirstName());
        when(skiers.lockById(9L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.updateSkier(skier(9L))).getStatus());
    }

    private static Skier skier(Long id) {
        Skier skier = new Skier();
        skier.setNumSkier(id);
        skier.setFirstName("Amina");
        skier.setLastName("Test");
        skier.setCity("Tunis");
        skier.setDateOfBirth(LocalDate.of(2000, 1, 1));
        skier.setPistes(new HashSet<>());
        return skier;
    }

    private static Subscription subscription(Long id) {
        Subscription subscription = new Subscription();
        subscription.setNumSub(id);
        subscription.setTypeSub(TypeSubscription.MONTHLY);
        subscription.setStartDate(LocalDate.of(2027, 1, 1));
        subscription.setPrice(50f);
        return subscription;
    }
}
