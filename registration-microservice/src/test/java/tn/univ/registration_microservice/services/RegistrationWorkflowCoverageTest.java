package tn.univ.registration_microservice.services;

import feign.FeignException;
import feign.Request;
import feign.Response;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RegistrationWorkflowCoverageTest {

    @Mock private IRegistrationRepository registrations;
    @Mock private ResilientSkierClient skierClient;
    @Mock private ICourseRepository courses;
    @Mock private PlanningSlotRepository slots;
    @Mock private IInstructorRepository instructors;
    @Mock private EntityManager entityManager;
    @InjectMocks private RegistrationServicesImpl service;

    private final LocalDateTime start = LocalDateTime.now().plusDays(7).withMinute(0).withSecond(0).withNano(0);
    private Course course;
    private PlanningSlot slot;
    private SkierDto skier;

    @BeforeEach
    void setUp() {
        course = course(20L);
        slot = slot(30L, course, start, SlotStatus.OPEN);
        skier = new SkierDto(10L, "Amina", "Test", LocalDate.of(1990, 1, 1), "Tunis");
    }

    @Test
    void addRegistrationEntryPointsValidateInputAndCreateForSlot() {
        prepareRegistration(Collections.emptyList(), Collections.emptyList());
        when(registrations.save(any(Registration.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Registration input = new Registration();
        input.setPlanningSlot(slot(30L, course, start, SlotStatus.OPEN));

        assertSame(slot, service.addRegistrationAndAssignToSkier(input, 10L).getPlanningSlot());

        input.setNumRegistration(1L);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.addRegistrationAndAssignToSkier(input, 10L)).getStatus());
        input.setNumRegistration(null);
        input.setPlanningSlot(null);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.addRegistrationAndAssignToSkier(input, 10L)).getStatus());
    }

    @Test
    void addRegistrationWithCourseRejectsMissingOrMismatchedCourseAndSlot() {
        Registration input = new Registration();
        PlanningSlot reference = new PlanningSlot();
        reference.setId(30L);
        input.setPlanningSlot(reference);

        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.addRegistrationAndAssignToSkierAndCourse(input, 10L, 20L)).getStatus());
        when(courses.existsById(20L)).thenReturn(true);
        when(slots.findById(30L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.addRegistrationAndAssignToSkierAndCourse(input, 10L, 20L)).getStatus());

        Course anotherCourse = course(21L);
        when(slots.findById(30L)).thenReturn(Optional.of(slot(30L, anotherCourse, start, SlotStatus.OPEN)));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.addRegistrationAndAssignToSkierAndCourse(input, 10L, 20L)).getStatus());
    }

    @Test
    void assignRegistrationToCourseReturnsSameCourseAndRejectsInvalidTransitions() {
        Registration existing = registration(10L, slot, course, false);
        when(registrations.findById(5L)).thenReturn(Optional.of(existing));
        when(courses.existsById(20L)).thenReturn(true);
        assertSame(existing, service.assignRegistrationToCourse(5L, 20L));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.assignRegistrationToCourse(0L, 20L)).getStatus());
        when(registrations.findById(6L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.assignRegistrationToCourse(6L, 20L)).getStatus());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.assignRegistrationToCourse(5L, 22L)).getStatus());
        when(registrations.findById(7L)).thenReturn(Optional.of(registration(10L, slot, course, true)));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.assignRegistrationToCourse(7L, 20L)).getStatus());
        when(courses.existsById(21L)).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.assignRegistrationToCourse(5L, 21L)).getStatus());
    }

    @Test
    void instructorWeeksRequireAnExistingInstructorAndSupport() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.numWeeksCourseOfInstructorBySupport(1L, null)).getStatus());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.numWeeksCourseOfInstructorBySupport(1L, Support.SKI)).getStatus());
        when(instructors.existsById(1L)).thenReturn(true);
        when(registrations.numWeeksCourseOfInstructorBySupport(1L, Support.SKI)).thenReturn(List.of(3, 8));
        assertEquals(List.of(3, 8), service.numWeeksCourseOfInstructorBySupport(1L, Support.SKI));
    }

    @Test
    void cancellationHandlesMissingStartedAlreadyCancelledAndFullSlot() {
        when(registrations.findById(1L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class, () -> service.cancel(1L)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> service.cancel(0L)).getStatus());

        Registration current = registration(10L, slot, course, false);
        slot.setStatus(SlotStatus.FULL);
        when(registrations.findById(2L)).thenReturn(Optional.of(current));
        when(slots.lockById(30L)).thenReturn(Optional.of(slot));
        service.cancel(2L);
        assertTrue(current.isCancelled());
        assertEquals(SlotStatus.OPEN, slot.getStatus());

        Registration alreadyCancelled = registration(10L, slot, course, true);
        when(registrations.findById(3L)).thenReturn(Optional.of(alreadyCancelled));
        service.cancel(3L);
        assertTrue(alreadyCancelled.isCancelled());

        slot.setStartTime(LocalDateTime.now().minusMinutes(1));
        Registration started = registration(10L, slot, course, false);
        when(registrations.findById(4L)).thenReturn(Optional.of(started));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.cancel(4L)).getStatus());
        verify(entityManager, atLeastOnce()).refresh(any());
    }

    @Test
    void skierLookupMapsRemoteNotFoundAndReturnsRegistrationsWhenPresent() {
        when(skierClient.getSkier(10L)).thenReturn(skier);
        when(registrations.findBySkierId(10L)).thenReturn(List.of(registration(10L, slot, course, false)));
        assertEquals(1, service.bySkier(10L).size());

        when(skierClient.getSkier(11L)).thenThrow(feignNotFound());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class, () -> service.bySkier(11L)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> service.bySkier(0L)).getStatus());
    }

    @Test
    void searchValidatesRangeAndCourseAndFiltersByOverlapAndCourse() {
        Registration matching = registration(10L, slot, course, false);
        Registration otherCourse = registration(10L, slot(31L, course(21L), start, SlotStatus.OPEN), course(21L), false);
        Registration noSlot = registration(10L, null, course, false);
        when(registrations.findAll()).thenReturn(List.of(matching, otherCourse, noSlot));
        when(courses.existsById(20L)).thenReturn(true);
        LocalDateTime from = start.plusMinutes(30);
        LocalDateTime to = start.plusHours(2);

        assertEquals(List.of(matching), service.search(from, to, 20L));
        assertEquals(2, service.search(from, to, null).size());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.search(to, from, null)).getStatus());
        when(courses.existsById(99L)).thenReturn(false);
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.search(from, to, 99L)).getStatus());
    }

    @Test
    void legacyCourseWeekStillPreventsDuplicateRegistration() {
        Registration historic = registration(10L, null, course, false);
        historic.setNumWeek(start.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR));
        prepareRegistration(List.of(historic), Collections.emptyList());

        BusinessException error = assertThrows(BusinessException.class, () -> service.registerSlot(10L, 30L));
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertTrue(error.getMessage().contains("historique"));
        verify(registrations, never()).save(any(Registration.class));
    }

    private void prepareRegistration(List<Registration> skierRegistrations, List<Registration> slotRegistrations) {
        when(skierClient.getSkier(10L)).thenReturn(skier);
        when(slots.lockById(30L)).thenReturn(Optional.of(slot));
        when(registrations.findBySkierId(10L)).thenReturn(skierRegistrations);
        when(registrations.findByPlanningSlot_Id(30L)).thenReturn(slotRegistrations);
    }

    private static FeignException.NotFound feignNotFound() {
        Request request = Request.create(Request.HttpMethod.GET, "/skier/11", Collections.emptyMap(),
                null, StandardCharsets.UTF_8, null);
        return (FeignException.NotFound) FeignException.errorStatus("getSkier",
                Response.builder().status(404).request(request).build());
    }

    private static Course course(Long id) {
        Course course = new Course();
        course.setNumCourse(id);
        course.setTypeCourse(TypeCourse.COLLECTIVE_ADULT);
        return course;
    }

    private static PlanningSlot slot(Long id, Course course, LocalDateTime start, SlotStatus status) {
        PlanningSlot slot = new PlanningSlot();
        slot.setId(id);
        slot.setCourse(course);
        slot.setStartTime(start);
        slot.setEndTime(start.plusHours(1));
        slot.setMaxCapacity(5);
        slot.setStatus(status);
        return slot;
    }

    private static Registration registration(Long skierId, PlanningSlot slot, Course course, boolean cancelled) {
        Registration registration = new Registration();
        registration.setSkierId(skierId);
        registration.setPlanningSlot(slot);
        registration.setCourse(course);
        registration.setCancelled(cancelled);
        return registration;
    }
}
