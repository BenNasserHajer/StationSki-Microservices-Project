package tn.univ.registration_microservice.controllers;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import tn.univ.registration_microservice.dto.Requests;
import tn.univ.registration_microservice.entities.*;
import tn.univ.registration_microservice.services.*;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ControllerDelegationTest {
    @Mock private ICourseServices courseServices;
    @Mock private IInstructorServices instructorServices;
    @Mock private IPlanningServices planningServices;
    @Mock private IRegistrationServices registrationServices;
    @Mock private HttpServletRequest request;
    @InjectMocks private CourseRestController courseController;
    @InjectMocks private InstructorRestController instructorController;
    @InjectMocks private PlanningRestController planningController;
    @InjectMocks private RegistrationRestController registrationController;
    @InjectMocks private ApiExceptionHandler exceptionHandler;

    @Test
    void shouldDelegateCourseEndpointsAndMapCourseInput() {
        Course course = new Course();
        Registration registration = new Registration();
        Instructor instructor = new Instructor();
        when(courseServices.search(TypeCourse.INDIVIDUAL, Support.SKI, 2)).thenReturn(List.of(course));
        when(courseServices.registrations(1L)).thenReturn(List.of(registration));
        when(courseServices.participants(1L)).thenReturn(3L);
        when(courseServices.instructors(1L)).thenReturn(List.of(instructor));
        when(courseServices.retrieveAllCourses()).thenReturn(List.of(course));
        when(courseServices.retrieveCourse(1L)).thenReturn(course);
        when(courseServices.addCourse(any(Course.class))).thenReturn(course);
        when(courseServices.updateCourse(any(Course.class))).thenReturn(course);
        Requests.CourseInput input = new Requests.CourseInput();
        input.setLevel(2);
        input.setTypeCourse(TypeCourse.INDIVIDUAL);
        input.setSupport(Support.SKI);
        input.setPrice(65f);
        input.setTimeSlot(45);

        assertSame(course, courseController.addCourse(input));
        assertSame(course, courseController.updateCourse(input));
        assertSame(course, courseController.getById(1L));
        assertEquals(List.of(course), courseController.getAllCourses());
        assertEquals(List.of(course), courseController.search(TypeCourse.INDIVIDUAL, Support.SKI, 2));
        assertEquals(List.of(registration), courseController.registrations(1L));
        assertEquals(3L, courseController.participants(1L));
        assertEquals(List.of(instructor), courseController.instructors(1L));
        courseController.delete(1L);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseServices).addCourse(captor.capture());
        assertEquals(2, captor.getValue().getLevel());
        assertEquals(65f, captor.getValue().getPrice());
        verify(courseServices).removeCourse(1L);
    }

    @Test
    void shouldDelegateInstructorEndpointsAndMapCourseReferences() {
        Instructor instructor = new Instructor();
        Course course = new Course();
        when(instructorServices.assignCourse(1L, 2L)).thenReturn(instructor);
        when(instructorServices.unassignCourse(1L, 2L)).thenReturn(instructor);
        when(instructorServices.courses(1L)).thenReturn(Set.of(course));
        when(instructorServices.search("Amina")).thenReturn(List.of(instructor));
        when(instructorServices.addInstructor(any(Instructor.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(instructorServices.addInstructorAndAssignToCourse(any(Instructor.class), eq(2L))).thenReturn(instructor);
        when(instructorServices.retrieveAllInstructors()).thenReturn(List.of(instructor));
        when(instructorServices.updateInstructor(any(Instructor.class))).thenReturn(instructor);
        when(instructorServices.retrieveInstructor(1L)).thenReturn(instructor);

        Requests.InstructorInput input = new Requests.InstructorInput();
        input.setFirstName("Amina");
        input.setLastName("Test");
        input.setDateOfHire(java.time.LocalDate.now());
        Requests.CourseReference reference = new Requests.CourseReference();
        reference.setNumCourse(2L);
        input.setCourses(new HashSet<>(Set.of(reference)));

        assertSame(instructor, instructorController.assign(1L, 2L));
        assertSame(instructor, instructorController.unassign(1L, 2L));
        assertEquals(Set.of(course), instructorController.courses(1L));
        assertEquals(List.of(instructor), instructorController.search("Amina"));
        assertEquals("Amina", instructorController.addInstructor(input).getFirstName());
        assertSame(instructor, instructorController.addAndAssignToInstructor(input, 2L));
        assertEquals(List.of(instructor), instructorController.getAllInstructors());
        assertSame(instructor, instructorController.updateInstructor(input));
        assertSame(instructor, instructorController.getById(1L));
        instructorController.delete(1L);

        ArgumentCaptor<Instructor> captor = ArgumentCaptor.forClass(Instructor.class);
        verify(instructorServices).addInstructor(captor.capture());
        assertEquals(1, captor.getValue().getCourses().size());
        assertEquals(2L, captor.getValue().getCourses().iterator().next().getNumCourse());
        verify(instructorServices).removeInstructor(1L);
    }

    @Test
    void shouldDelegatePlanningEndpointsWithCorrectSearchModes() {
        Requests.Availability availabilityInput = new Requests.Availability();
        Requests.Slot slotInput = new Requests.Slot();
        InstructorAvailability availability = new InstructorAvailability();
        PlanningSlot slot = new PlanningSlot();
        List<PlanningSlot> expected = List.of(slot);
        LocalDateTime from = LocalDateTime.of(2030, 1, 1, 9, 0);
        LocalDateTime to = from.plusHours(2);
        when(planningServices.addAvailability(1L, availabilityInput)).thenReturn(availability);
        when(planningServices.availability(1L)).thenReturn(List.of(availability));
        when(planningServices.create(slotInput)).thenReturn(slot);
        when(planningServices.get(2L)).thenReturn(slot);
        when(planningServices.update(2L, slotInput)).thenReturn(slot);
        when(planningServices.search(from, to, 3L, 4L, false)).thenReturn(expected);
        when(planningServices.search(from, to, 3L, null, true)).thenReturn(expected);

        assertSame(availability, planningController.add(1L, availabilityInput));
        assertEquals(List.of(availability), planningController.availability(1L));
        assertSame(slot, planningController.create(slotInput));
        assertSame(slot, planningController.get(2L));
        assertSame(slot, planningController.update(2L, slotInput));
        assertEquals(expected, planningController.search(from, to, 3L, 4L));
        assertEquals(expected, planningController.available(from, to, 3L));
        planningController.cancel(2L);

        verify(planningServices).search(from, to, 3L, 4L, false);
        verify(planningServices).search(from, to, 3L, null, true);
        verify(planningServices).cancel(2L);
    }

    @Test
    void shouldDelegateRegistrationEndpointsAndMapInputWithOptionalSlot() {
        Registration expected = new Registration();
        List<Registration> registrations = List.of(expected);
        LocalDateTime from = LocalDateTime.of(2030, 1, 1, 9, 0);
        LocalDateTime to = from.plusDays(1);
        when(registrationServices.registerSlot(10L, 20L)).thenReturn(expected);
        when(registrationServices.bySkier(10L)).thenReturn(registrations);
        when(registrationServices.search(from, to, 5L)).thenReturn(registrations);
        when(registrationServices.addRegistrationAndAssignToSkier(any(Registration.class), eq(10L))).thenReturn(expected);
        when(registrationServices.assignRegistrationToCourse(1L, 5L)).thenReturn(expected);
        when(registrationServices.addRegistrationAndAssignToSkierAndCourse(any(Registration.class), eq(10L), eq(5L)))
                .thenReturn(expected);
        when(registrationServices.numWeeksCourseOfInstructorBySupport(3L, Support.SKI)).thenReturn(List.of(1, 2));
        Requests.RegistrationInput input = new Requests.RegistrationInput();
        input.setNumRegistration(8L);
        input.setNumWeek(12);
        Requests.PlanningSlotReference slotReference = new Requests.PlanningSlotReference();
        slotReference.setId(20L);
        input.setPlanningSlot(slotReference);

        assertSame(expected, registrationController.register(10L, 20L));
        assertEquals(registrations, registrationController.bySkier(10L));
        assertEquals(registrations, registrationController.search(from, to, 5L));
        assertSame(expected, registrationController.addAndAssignToSkier(input, 10L));
        assertSame(expected, registrationController.assignToCourse(1L, 5L));
        assertSame(expected, registrationController.addAndAssignToSkierAndCourse(input, 10L, 5L));
        assertEquals(List.of(1, 2), registrationController.numWeeksCourseOfInstructorBySupport(3L, Support.SKI));
        registrationController.cancel(4L);

        ArgumentCaptor<Registration> captor = ArgumentCaptor.forClass(Registration.class);
        verify(registrationServices).addRegistrationAndAssignToSkier(captor.capture(), eq(10L));
        assertEquals(8L, captor.getValue().getNumRegistration());
        assertEquals(12, captor.getValue().getNumWeek());
        assertEquals(20L, captor.getValue().getPlanningSlot().getId());
        verify(registrationServices).cancel(4L);

        Requests.RegistrationInput noSlot = new Requests.RegistrationInput();
        when(registrationServices.addRegistrationAndAssignToSkier(any(Registration.class), eq(11L))).thenAnswer(invocation -> {
            Registration mapped = invocation.getArgument(0);
            assertNull(mapped.getPlanningSlot());
            return mapped;
        });
        registrationController.addAndAssignToSkier(noSlot, 11L);
    }

    @Test
    void shouldMapBusinessInvalidConflictAndDatabaseExceptionsToHttpResponses() {
        when(request.getRequestURI()).thenReturn("/api/test");
        var business = exceptionHandler.business(new BusinessException(HttpStatus.NOT_FOUND, "missing"), request);
        assertEquals(HttpStatus.NOT_FOUND, business.getStatusCode());
        assertEquals("missing", business.getBody().getMessage());
        assertEquals("/api/test", business.getBody().getPath());
        assertNotNull(business.getBody().getTimestamp());

        var invalid = exceptionHandler.invalid(new IllegalArgumentException(), request);
        assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());
        assertTrue(invalid.getBody().getMessage().contains("Requête invalide"));

        var conflict = exceptionHandler.conflict(new DataIntegrityViolationException("duplicate"), request);
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
        assertTrue(conflict.getBody().getMessage().contains("Conflit"));

        var unavailable = exceptionHandler.databaseUnavailable(
                new org.springframework.transaction.CannotCreateTransactionException("offline"), request);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unavailable.getStatusCode());
        assertTrue(unavailable.getBody().getMessage().contains("indisponible"));
    }
}
