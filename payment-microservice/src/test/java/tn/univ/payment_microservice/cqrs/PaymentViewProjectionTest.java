package tn.univ.payment_microservice.cqrs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentViewProjectionTest {
    @Mock private PaymentViewRepository repository;
    @InjectMocks private PaymentViewProjection projection;

    @Test
    void shouldProjectRecordedPaymentAndAnswerQueries() {
        PaymentRecordedEvent event = new PaymentRecordedEvent("p-1", 2L, 3L, 20.5, "CARD", "now");
        when(repository.findBySkierId(2L)).thenReturn(List.of(new PaymentView()));

        projection.on(event);
        var saved = org.mockito.ArgumentCaptor.forClass(PaymentView.class);
        verify(repository).save(saved.capture());
        assertEquals("p-1", saved.getValue().getPaymentId());
        assertEquals(2L, saved.getValue().getSkierId());
        assertEquals(3L, saved.getValue().getSubscriptionId());
        assertEquals(20.5, saved.getValue().getAmount());
        assertEquals("CARD", saved.getValue().getMethod());
        assertEquals("now", saved.getValue().getRecordedAt());

        PaymentView expected = new PaymentView();
        when(repository.findById("p-1")).thenReturn(Optional.of(expected));
        assertSame(expected, projection.handle(new GetPaymentByIdQuery("p-1")));
        assertEquals(1, projection.handle(new GetPaymentsBySkierQuery(2L)).payments().size());    }

    @Test
    void shouldReportMissingPaymentView() {
        when(repository.findById("missing")).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class,
                () -> projection.handle(new GetPaymentByIdQuery("missing")));
    }
}
