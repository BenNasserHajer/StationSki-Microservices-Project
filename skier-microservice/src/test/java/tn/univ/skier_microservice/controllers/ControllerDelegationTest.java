package tn.univ.skier_microservice.controllers;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import tn.univ.skier_microservice.dto.Requests;
import tn.univ.skier_microservice.entities.*;
import tn.univ.skier_microservice.services.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ControllerDelegationTest {
    @Mock private ISkierServices skierServices;
    @Mock private IPisteServices pisteServices;
    @Mock private ISubscriptionServices subscriptionServices;
    @Mock private HttpServletRequest request;
    @InjectMocks private SkierRestController skierController;
    @InjectMocks private PisteRestController pisteController;
    @InjectMocks private SubscriptionRestController subscriptionController;
    @InjectMocks private ApiExceptionHandler exceptionHandler;

    @Test
    void shouldDelegateSkierEndpointsAndMapNestedSubscriptionInput() {
        Skier skier = new Skier();
        Page<Skier> page = new PageImpl<>(List.of(skier));
        when(skierServices.updateSkier(any(Skier.class))).thenReturn(skier);
        when(skierServices.search("Amina", "Tunis", 0, 20)).thenReturn(page);
        when(skierServices.addSkier(any(Skier.class))).thenReturn(skier);
        when(skierServices.assignSkierToSubscription(1L, 2L)).thenReturn(skier);
        when(skierServices.assignSkierToPiste(1L, 3L)).thenReturn(skier);
        when(skierServices.retrieveSkiersBySubscriptionType(TypeSubscription.ANNUAL)).thenReturn(List.of(skier));
        when(skierServices.retrieveSkier(1L)).thenReturn(skier);
        when(skierServices.retrieveAllSkiers()).thenReturn(List.of(skier));

        Requests.SkierInput input = new Requests.SkierInput();
        input.setFirstName("Amina");
        input.setLastName("Test");
        input.setCity("Tunis");
        input.setDateOfBirth(LocalDate.of(2000, 1, 1));
        Requests.SubscriptionInput nested = new Requests.SubscriptionInput();
        nested.setNumSub(2L);
        nested.setTypeSub(TypeSubscription.ANNUAL);
        nested.setPrice(400f);
        nested.setStartDate(LocalDate.of(2027, 1, 1));
        input.setSubscription(nested);

        assertSame(skier, skierController.update(input));
        assertSame(page, skierController.search("Amina", "Tunis", 0, 20));
        assertSame(skier, skierController.addSkier(input));
        assertSame(skier, skierController.assignToSubscription(1L, 2L));
        assertSame(skier, skierController.assignToPiste(1L, 3L));
        assertEquals(List.of(skier), skierController.retrieveSkiersBySubscriptionType(TypeSubscription.ANNUAL));
        assertSame(skier, skierController.getById(1L));
        assertEquals(List.of(skier), skierController.getAllSkiers());
        skierController.deleteById(1L);

        ArgumentCaptor<Skier> captor = ArgumentCaptor.forClass(Skier.class);
        verify(skierServices).addSkier(captor.capture());
        assertEquals("Amina", captor.getValue().getFirstName());
        assertEquals(2L, captor.getValue().getSubscription().getNumSub());
        verify(skierServices).removeSkier(1L);
    }

    @Test
    void shouldDelegatePisteEndpointsAndMapPisteInput() {
        Piste piste = new Piste();
        Skier skier = new Skier();
        when(pisteServices.updatePiste(any(Piste.class))).thenReturn(piste);
        when(pisteServices.search(Color.GREEN)).thenReturn(List.of(piste));
        when(pisteServices.skiers(1L)).thenReturn(Set.of(skier));
        when(pisteServices.addPiste(any(Piste.class))).thenReturn(piste);
        when(pisteServices.retrieveAllPistes()).thenReturn(List.of(piste));
        when(pisteServices.retrievePiste(1L)).thenReturn(piste);
        Requests.PisteInput input = new Requests.PisteInput();
        input.setNamePiste("Verte");
        input.setColor(Color.GREEN);
        input.setLength(1200);
        input.setSlope(15);

        assertSame(piste, pisteController.update(input));
        assertEquals(List.of(piste), pisteController.search(Color.GREEN));
        assertEquals(Set.of(skier), pisteController.skiers(1L));
        assertSame(piste, pisteController.addPiste(input));
        assertEquals(List.of(piste), pisteController.getAllPistes());
        assertSame(piste, pisteController.getById(1L));
        pisteController.deleteById(1L);

        ArgumentCaptor<Piste> captor = ArgumentCaptor.forClass(Piste.class);
        verify(pisteServices).addPiste(captor.capture());
        assertEquals("Verte", captor.getValue().getNamePiste());
        assertEquals(1200, captor.getValue().getLength());
        verify(pisteServices).removePiste(1L);
    }

    @Test
    void shouldDelegateSubscriptionEndpointsAndMapInputs() {
        Subscription subscription = new Subscription();
        Set<Subscription> subscriptions = Set.of(subscription);
        List<Subscription> byDate = List.of(subscription);
        LocalDate start = LocalDate.of(2027, 1, 1);
        LocalDate end = start.plusMonths(1);
        when(subscriptionServices.status(1L, start)).thenReturn("ACTIVE");
        when(subscriptionServices.addSubscription(any(Subscription.class))).thenReturn(subscription);
        when(subscriptionServices.retrieveSubscriptionById(1L)).thenReturn(subscription);
        when(subscriptionServices.getSubscriptionByType(TypeSubscription.MONTHLY)).thenReturn(subscriptions);
        when(subscriptionServices.updateSubscription(any(Subscription.class))).thenReturn(subscription);
        when(subscriptionServices.retrieveSubscriptionsByDates(start, end)).thenReturn(byDate);

        Requests.SubscriptionInput input = new Requests.SubscriptionInput();
        input.setTypeSub(TypeSubscription.MONTHLY);
        input.setStartDate(start);
        input.setEndDate(end);
        input.setPrice(50f);
        assertSame(subscription, subscriptionController.addSubscription(input));
        assertSame(subscription, subscriptionController.updateSubscription(input));
        assertSame(subscription, subscriptionController.getById(1L));
        assertEquals(subscriptions, subscriptionController.getSubscriptionsByType(TypeSubscription.MONTHLY));
        assertEquals(byDate, subscriptionController.getSubscriptionsByDates(start, end));
        assertEquals("ACTIVE", subscriptionController.status(1L, start));
        subscriptionController.delete(1L);

        ArgumentCaptor<Subscription> captor = ArgumentCaptor.forClass(Subscription.class);
        verify(subscriptionServices).addSubscription(captor.capture());
        assertEquals(TypeSubscription.MONTHLY, captor.getValue().getTypeSub());
        assertEquals(50f, captor.getValue().getPrice());
        verify(subscriptionServices).removeSubscription(1L);
    }

    @Test
    void shouldMapBusinessInvalidConflictAndDatabaseExceptions() {
        when(request.getRequestURI()).thenReturn("/skier/test");
        var business = exceptionHandler.business(new BusinessException(HttpStatus.NOT_FOUND, "missing"), request);
        assertEquals(HttpStatus.NOT_FOUND, business.getStatusCode());
        assertEquals("missing", business.getBody().getMessage());
        assertEquals("/skier/test", business.getBody().getPath());
        assertNotNull(business.getBody().getTimestamp());

        var invalid = exceptionHandler.invalid(new IllegalArgumentException(), request);
        assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());
        var conflict = exceptionHandler.conflict(new DataIntegrityViolationException("duplicate"), request);
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
        var unavailable = exceptionHandler.databaseUnavailable(
                new org.springframework.transaction.CannotCreateTransactionException("offline"), request);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unavailable.getStatusCode());
    }
}
