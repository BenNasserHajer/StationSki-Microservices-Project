package tn.univ.skier_microservice.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import tn.univ.skier_microservice.entities.*;
import tn.univ.skier_microservice.repositories.IPisteRepository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PisteServicesTest {
    @Mock private IPisteRepository pistes;
    @InjectMocks private PisteServicesImpl service;

    @Test
    void shouldRetrieveAndAddPistes() {
        Piste piste = piste(null);
        when(pistes.findAll()).thenReturn(List.of(piste));
        when(pistes.save(piste)).thenReturn(piste);

        assertSame(pistes.findAll(), service.retrieveAllPistes());
        assertSame(piste, service.addPiste(piste));
        assertNotNull(piste.getSkiers());
        assertTrue(piste.getSkiers().isEmpty());
    }

    @Test
    void shouldRejectPisteWithInvalidIdOrProperties() {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.addPiste(piste(1L))).getStatus());
        Piste invalid = piste(null);
        invalid.setSlope(91);
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.addPiste(invalid)).getStatus());
        verify(pistes, never()).save(any(Piste.class));
    }

    @Test
    void shouldUpdatePisteAndRejectMissingRecord() {
        Piste current = piste(1L);
        Piste input = piste(1L);
        input.setNamePiste("Nouvelle");
        when(pistes.findById(1L)).thenReturn(Optional.of(current));
        when(pistes.save(current)).thenReturn(current);

        assertSame(current, service.updatePiste(input));
        assertEquals("Nouvelle", current.getNamePiste());
        when(pistes.findById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(BusinessException.class, () -> service.updatePiste(piste(2L))).getStatus());
    }

    @Test
    void shouldSearchAndRemoveOnlyUnassignedPistes() {
        Piste ski = piste(1L);
        Piste snowboard = piste(2L);
        snowboard.setColor(Color.BLACK);
        when(pistes.findAll()).thenReturn(List.of(ski, snowboard));
        assertEquals(List.of(ski), service.search(Color.GREEN));
        assertEquals(2, service.search(null).size());
        when(pistes.findById(1L)).thenReturn(Optional.of(ski));
        ski.setSkiers(Collections.emptySet());
        service.removePiste(1L);
        verify(pistes).delete(ski);

        Piste assigned = piste(3L);
        assigned.setSkiers(Set.of(new Skier()));
        when(pistes.findById(3L)).thenReturn(Optional.of(assigned));
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(BusinessException.class, () -> service.removePiste(3L)).getStatus());
    }

    @Test
    void shouldReturnSkiersForPisteAndRejectInvalidId() {
        Piste piste = piste(1L);
        when(pistes.findById(1L)).thenReturn(Optional.of(piste));
        assertSame(piste.getSkiers(), service.skiers(1L));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.retrievePiste(0L)).getStatus());
    }

    private static Piste piste(Long id) {
        Piste piste = new Piste();
        piste.setNumPiste(id);
        piste.setNamePiste("Verte");
        piste.setColor(Color.GREEN);
        piste.setLength(1200);
        piste.setSlope(15);
        piste.setSkiers(Collections.emptySet());
        return piste;
    }
}
