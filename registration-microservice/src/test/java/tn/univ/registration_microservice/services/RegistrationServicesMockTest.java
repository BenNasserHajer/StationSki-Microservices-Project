package tn.univ.registration_microservice.services;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import tn.univ.registration_microservice.clients.ResilientSkierClient;
import tn.univ.registration_microservice.clients.SkierDto;
import tn.univ.registration_microservice.entities.*;
import tn.univ.registration_microservice.repositories.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.IsoFields;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Tests unitaires des règles d'inscription. Aucun Spring, aucune base : le service skier
 * (autre microservice) est simulé par un mock de ResilientSkierClient.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RegistrationServicesMockTest {

    @Mock private IRegistrationRepository registrations;
    @Mock private ResilientSkierClient skierClient;
    @Mock private ICourseRepository courses;
    @Mock private PlanningSlotRepository slots;
    @Mock private IInstructorRepository instructors;
    @Mock private EntityManager entityManager;
    @InjectMocks private RegistrationServicesImpl service;

    private SkierDto adult;
    private Course adultCourse;
    private PlanningSlot openSlot;

    @BeforeEach
    void setUp() {
        adult = skier(10L, LocalDate.of(1990, 1, 1));
        adultCourse = course(20L, TypeCourse.COLLECTIVE_ADULT);
        openSlot = slot(30L, adultCourse, LocalDateTime.now().plusDays(4), 2, SlotStatus.OPEN);
    }

    @Test
    void registerSlotPersistsRegistrationAndMarksLastSeatFull() {
        openSlot.setMaxCapacity(1);
        prepare(adult, openSlot, Collections.emptyList(), Collections.emptyList());
        when(registrations.save(any(Registration.class))).thenAnswer(i -> i.getArgument(0));

        Registration result = service.registerSlot(10L, 30L);

        assertEquals(10L, result.getSkierId());
        assertSame(adultCourse, result.getCourse());
        assertSame(openSlot, result.getPlanningSlot());
        assertEquals(openSlot.getStartTime().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), result.getNumWeek());
        assertFalse(result.isCancelled());
        assertEquals(SlotStatus.FULL, openSlot.getStatus());
        verify(registrations).save(result);
    }

    @Test
    void registerSlotRejectsInvalidIdsBeforeAnyRemoteCall() {
        BusinessException error = assertThrows(BusinessException.class, () -> service.registerSlot(0L, 30L));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(skierClient, slots);
    }

    @Test
    void registerSlotReportsMissingSlot() {
        when(skierClient.getSkier(10L)).thenReturn(adult);
        when(slots.lockById(30L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.registerSlot(10L, 30L)).getStatus());
        verify(registrations, never()).save(any(Registration.class));
    }

    @Test
    void registerSlotPropagatesSkierServiceFailure() {
        BusinessException unavailable = new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Service skieur indisponible");
        when(skierClient.getSkier(10L)).thenThrow(unavailable);
        BusinessException error = assertThrows(BusinessException.class, () -> service.registerSlot(10L, 30L));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatus());
        verify(slots, never()).lockById(anyLong());
    }

    @Test
    void registerSlotRejectsClosedAndAlreadyStartedSlots() {
        openSlot.setStatus(SlotStatus.CANCELLED);
        prepare(adult, openSlot, Collections.emptyList(), Collections.emptyList());
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.registerSlot(10L, 30L)).getStatus());

        openSlot.setStatus(SlotStatus.OPEN);
        openSlot.setStartTime(LocalDateTime.now().minusMinutes(1));
        prepare(adult, openSlot, Collections.emptyList(), Collections.emptyList());
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.registerSlot(10L, 30L)).getStatus());
        verify(registrations, never()).save(any(Registration.class));
    }

    @Test
    void registerSlotRequiresDateOfBirth() {
        prepare(skier(10L, null), openSlot, Collections.emptyList(), Collections.emptyList());
        BusinessException error = assertThrows(BusinessException.class, () -> service.registerSlot(10L, 30L));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        assertTrue(error.getMessage().contains("naissance"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "16 ans refuse en cours enfants, 16, 0, COLLECTIVE_CHILDREN, false",
            "un jour avant 16 ans refuse en cours adultes, 16, 1, COLLECTIVE_ADULT, false",
            "exactement 16 ans accepte en cours adultes, 16, 0, COLLECTIVE_ADULT, true",
            "15 ans accepte en cours enfants, 15, 0, COLLECTIVE_CHILDREN, true",
            "5 ans accepte en cours individuel, 5, 0, INDIVIDUAL, true"
    })
    void registerSlotAppliesAgeRules(String scenario, int age, int daysAfterBirthday,
                                     TypeCourse courseType, boolean accepted) {
        LocalDate lessonDate = openSlot.getStartTime().toLocalDate();
        SkierDto candidate = skier(11L, lessonDate.minusYears(age).plusDays(daysAfterBirthday));
        PlanningSlot target = slot(31L, course(21L, courseType), openSlot.getStartTime(), 3, SlotStatus.OPEN);
        prepare(candidate, target, Collections.emptyList(), Collections.emptyList());
        when(registrations.save(any(Registration.class))).thenAnswer(i -> i.getArgument(0));

        if (accepted) {
            assertEquals(11L, service.registerSlot(11L, 31L).getSkierId());
        } else {
            BusinessException error = assertThrows(BusinessException.class, () -> service.registerSlot(11L, 31L));
            assertEquals(HttpStatus.CONFLICT, error.getStatus());
            verify(registrations, never()).save(any(Registration.class));
        }
    }

    @Test
    void registerSlotRejectsOverlappingSkierAppointments() {
        PlanningSlot conflicting = slot(32L, course(22L, TypeCourse.COLLECTIVE_ADULT),
                openSlot.getStartTime().plusMinutes(30), 4, SlotStatus.OPEN);
        Registration existing = registration(10L, conflicting, conflicting.getCourse(), false);
        prepare(adult, openSlot, Collections.singletonList(existing), Collections.emptyList());
        BusinessException error = assertThrows(BusinessException.class, () -> service.registerSlot(10L, 30L));
        assertTrue(error.getMessage().contains("conflit horaire"));
        verify(registrations, never()).save(any(Registration.class));
    }

    @Test
    void registerSlotRejectsAnotherLessonForSameCourseAndIsoWeek() {
        LocalDateTime monday = LocalDate.of(2030, 1, 7).atTime(10, 0);
        openSlot.setStartTime(monday);
        openSlot.setEndTime(monday.plusHours(1));
        PlanningSlot other = slot(33L, adultCourse, monday.plusHours(2), 4, SlotStatus.OPEN);
        Registration existing = registration(10L, other, adultCourse, false);
        prepare(adult, openSlot, Collections.singletonList(existing), Collections.emptyList());
        assertTrue(assertThrows(BusinessException.class, () -> service.registerSlot(10L, 30L))
                .getMessage().contains("semaine ISO"));
    }

    @Test
    void registerSlotAllowsSameCourseAgainInAnotherIsoWeek() {
        LocalDateTime monday = LocalDate.of(2030, 1, 7).atTime(10, 0);
        openSlot.setStartTime(monday);
        openSlot.setEndTime(monday.plusHours(1));
        PlanningSlot nextWeek = slot(36L, adultCourse, monday.plusWeeks(1), 2, SlotStatus.OPEN);
        Registration previousWeek = registration(10L, openSlot, adultCourse, false);
        prepare(adult, nextWeek, Collections.singletonList(previousWeek), Collections.emptyList());
        when(registrations.save(any(Registration.class))).thenAnswer(i -> i.getArgument(0));

        Registration result = service.registerSlot(10L, 36L);

        assertSame(nextWeek, result.getPlanningSlot());
    }

    @Test
    void registerSlotIgnoresCancelledRegistrationsAndCancelledSlots() {
        PlanningSlot slotOfCancelledRegistration = slot(40L, adultCourse, openSlot.getStartTime(), 2, SlotStatus.OPEN);
        PlanningSlot cancelledSlot = slot(41L, adultCourse, openSlot.getStartTime(), 2, SlotStatus.CANCELLED);
        Registration cancelledRegistration = registration(10L, slotOfCancelledRegistration, adultCourse, true);
        Registration onCancelledSlot = registration(10L, cancelledSlot, adultCourse, false);
        prepare(adult, openSlot, Arrays.asList(cancelledRegistration, onCancelledSlot), Collections.emptyList());
        when(registrations.save(any(Registration.class))).thenAnswer(i -> i.getArgument(0));

        assertSame(openSlot, service.registerSlot(10L, 30L).getPlanningSlot());
    }

    @Test
    void registerSlotCountsOnlyActiveRegistrationsAndRejectsFullCapacity() {
        PlanningSlot oneSeat = slot(34L, adultCourse, openSlot.getStartTime(), 1, SlotStatus.OPEN);
        Registration cancelled = registration(99L, oneSeat, adultCourse, true);
        prepare(adult, oneSeat, Collections.emptyList(), Collections.singletonList(cancelled));
        when(registrations.save(any(Registration.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals(SlotStatus.FULL, service.registerSlot(10L, 34L).getPlanningSlot().getStatus());

        PlanningSlot fullSlot = slot(35L, adultCourse, openSlot.getStartTime(), 1, SlotStatus.OPEN);
        prepare(adult, fullSlot, Collections.emptyList(),
                Collections.singletonList(registration(98L, fullSlot, adultCourse, false)));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.registerSlot(10L, 35L)).getStatus());
    }

    @Test
    void nextAvailableSlotReturnsEarliestFutureOpenSlotForCourse() {
        PlanningSlot later = slot(37L, adultCourse, openSlot.getStartTime().plusDays(2), 2, SlotStatus.OPEN);
        PlanningSlot wrongCourse = slot(38L, course(23L, TypeCourse.COLLECTIVE_ADULT),
                openSlot.getStartTime().minusDays(1), 2, SlotStatus.OPEN);
        PlanningSlot full = slot(39L, adultCourse, openSlot.getStartTime().minusHours(1), 2, SlotStatus.FULL);
        when(slots.findAll()).thenReturn(Arrays.asList(later, wrongCourse, full, openSlot));

        assertSame(openSlot, service.nextAvailableSlot(20L));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.nextAvailableSlot(999L)).getStatus());
    }

    // ---------- outils de test ----------
    private void prepare(SkierDto skier, PlanningSlot slot, List<Registration> skierRegistrations,
                         List<Registration> slotRegistrations) {
        when(skierClient.getSkier(skier.numSkier())).thenReturn(skier);
        when(slots.lockById(slot.getId())).thenReturn(Optional.of(slot));
        when(registrations.findBySkierId(skier.numSkier())).thenReturn(skierRegistrations);
        when(registrations.findByPlanningSlot_Id(slot.getId())).thenReturn(slotRegistrations);
    }

    private static SkierDto skier(Long id, LocalDate dateOfBirth) {
        return new SkierDto(id, "Amina", "Test", dateOfBirth, "Tunis");
    }

    private static Course course(Long id, TypeCourse type) {
        Course c = new Course();
        c.setNumCourse(id);
        c.setTypeCourse(type);
        return c;
    }

    private static PlanningSlot slot(Long id, Course course, LocalDateTime start, int capacity, SlotStatus status) {
        PlanningSlot s = new PlanningSlot();
        s.setId(id);
        s.setCourse(course);
        s.setStartTime(start);
        s.setEndTime(start.plusHours(1));
        s.setMaxCapacity(capacity);
        s.setStatus(status);
        return s;
    }

    private static Registration registration(Long skierId, PlanningSlot slot, Course course, boolean cancelled) {
        Registration r = new Registration();
        r.setSkierId(skierId);
        r.setPlanningSlot(slot);
        r.setCourse(course);
        r.setCancelled(cancelled);
        return r;
    }
}
