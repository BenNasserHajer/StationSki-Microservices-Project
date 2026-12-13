package tn.univ.registration_microservice.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import tn.univ.registration_microservice.dto.Requests;
import tn.univ.registration_microservice.entities.*;
import tn.univ.registration_microservice.repositories.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlanningServicesCoverageTest {

    @Mock private PlanningSlotRepository slots;
    @Mock private InstructorAvailabilityRepository availabilities;
    @Mock private IInstructorRepository instructors;
    @Mock private ICourseRepository courses;
    @Mock private IRegistrationRepository registrations;
    @InjectMocks private PlanningServicesImpl service;

    private LocalDate day;
    private Course course;
    private Instructor instructor;
    private InstructorAvailability availability;
    private PlanningSlot current;
    private Requests.Slot input;

    @BeforeEach
    void setUp() {
        day = LocalDate.now().plusDays(5);
        course = new Course();
        course.setNumCourse(1L);
        course.setTypeCourse(TypeCourse.COLLECTIVE_ADULT);
        instructor = new Instructor();
        instructor.setNumInstructor(2L);
        instructor.setCourses(new HashSet<>(Collections.singletonList(course)));
        availability = new InstructorAvailability();
        availability.setInstructor(instructor);
        availability.setDayOfWeek(day.getDayOfWeek());
        availability.setValidFrom(day);
        availability.setValidUntil(day);
        availability.setStartTime(LocalTime.of(8, 0));
        availability.setEndTime(LocalTime.of(18, 0));
        current = slot(5L, day.atTime(10, 0), day.atTime(11, 0), SlotStatus.OPEN);
        current.setCourse(course);
        current.setInstructor(instructor);
        input = slotInput(day.atTime(12, 0), day.atTime(13, 0));
    }

    @Test
    void availabilityCreationAndLookupValidateIdsInstructorsAndTimeRanges() {
        Requests.Availability request = new Requests.Availability();
        request.setDayOfWeek(day.getDayOfWeek());
        request.setStartTime(LocalTime.of(8, 0));
        request.setEndTime(LocalTime.of(18, 0));
        request.setValidFrom(day);
        request.setValidUntil(day);
        when(instructors.lockById(2L)).thenReturn(Optional.of(instructor));
        when(availabilities.save(any(InstructorAvailability.class))).thenAnswer(invocation -> invocation.getArgument(0));
        assertSame(instructor, service.addAvailability(2L, request).getInstructor());

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.addAvailability(0L, request)).getStatus());
        when(instructors.lockById(3L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.addAvailability(3L, request)).getStatus());
        request.setStartTime(LocalTime.of(19, 0));
        request.setEndTime(LocalTime.of(8, 0));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.addAvailability(2L, request)).getStatus());

        when(instructors.existsById(2L)).thenReturn(true);
        when(availabilities.findByInstructor_NumInstructor(2L)).thenReturn(List.of(availability));
        assertEquals(1, service.availability(2L).size());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.availability(3L)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.availability(0L)).getStatus());
    }

    @Test
    void getSlotReturnsExistingSlotAndRejectsInvalidOrMissingIds() {
        when(slots.findById(5L)).thenReturn(Optional.of(current));
        assertSame(current, service.get(5L));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> service.get(0L)).getStatus());
        when(slots.findById(6L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class, () -> service.get(6L)).getStatus());
    }

    @Test
    void createSlotSavesWhenInstructorIsAssociatedAndAvailable() {
        prepareValidSlot();
        when(slots.findAll()).thenReturn(Collections.emptyList());
        when(slots.save(any(PlanningSlot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PlanningSlot created = service.create(input);

        assertSame(course, created.getCourse());
        assertSame(instructor, created.getInstructor());
        assertEquals(SlotStatus.OPEN, created.getStatus());
        assertEquals(6, created.getMaxCapacity());
    }

    @Test
    void createSlotRejectsMissingEntitiesBadCapacityAndMissingAvailability() {
        when(courses.lockById(1L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class, () -> service.create(input)).getStatus());

        when(courses.lockById(1L)).thenReturn(Optional.of(course));
        when(instructors.lockById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class, () -> service.create(input)).getStatus());

        when(instructors.lockById(2L)).thenReturn(Optional.of(instructor));
        input.setMaxCapacity(7);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> service.create(input)).getStatus());
        input.setMaxCapacity(6);
        when(instructors.existsById(2L)).thenReturn(true);
        when(availabilities.findByInstructor_NumInstructor(2L)).thenReturn(Collections.emptyList());
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.create(input)).getStatus());

        instructor.setCourses(Collections.emptySet());
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.create(input)).getStatus());
    }

    @Test
    void updateSlotRejectsCancelledStartedAndPreviouslyBookedSlots() {
        when(slots.lockById(5L)).thenReturn(Optional.of(current));
        current.setStatus(SlotStatus.CANCELLED);
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.update(5L, input)).getStatus());
        current.setStatus(SlotStatus.OPEN);
        current.setStartTime(LocalDateTime.now().minusMinutes(1));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.update(5L, input)).getStatus());
        current.setStartTime(day.atTime(10, 0));
        when(registrations.findByPlanningSlot_Id(5L)).thenReturn(List.of(new Registration()));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.update(5L, input)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> service.update(0L, input)).getStatus());
        when(slots.lockById(6L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class, () -> service.update(6L, input)).getStatus());
    }

    @Test
    void cancelSlotCancelsItsRegistrationsAndRejectsStartedSlot() {
        Registration registration = new Registration();
        when(slots.lockById(5L)).thenReturn(Optional.of(current));
        when(registrations.findByPlanningSlot_Id(5L)).thenReturn(List.of(registration));
        service.cancel(5L);
        assertEquals(SlotStatus.CANCELLED, current.getStatus());
        assertTrue(registration.isCancelled());

        current.setStartTime(LocalDateTime.now().minusMinutes(1));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.cancel(5L)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> service.cancel(0L)).getStatus());
        when(slots.lockById(6L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class, () -> service.cancel(6L)).getStatus());
    }

    @Test
    void searchValidatesFiltersAndReturnsSortedMatchingSlots() {
        PlanningSlot earlier = slot(6L, day.atTime(9, 0), day.atTime(10, 0), SlotStatus.OPEN);
        earlier.setCourse(course);
        earlier.setInstructor(instructor);
        PlanningSlot full = slot(7L, day.atTime(11, 0), day.atTime(12, 0), SlotStatus.FULL);
        full.setCourse(course);
        full.setInstructor(instructor);
        when(slots.findAll()).thenReturn(List.of(current, earlier, full));
        when(courses.existsById(1L)).thenReturn(true);
        when(instructors.existsById(2L)).thenReturn(true);

        LocalDateTime from = day.atTime(9, 0);
        LocalDateTime to = day.atTime(14, 0);
        assertEquals(List.of(earlier, current), service.search(from, to, 1L, 2L, true));
        assertEquals(List.of(earlier, current, full), service.search(from, to, null, null, false));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.search(to, from, null, null, false)).getStatus());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.search(from, to, 9L, null, false)).getStatus());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.search(from, to, null, 9L, false)).getStatus());
    }

    private void prepareValidSlot() {
        when(courses.lockById(1L)).thenReturn(Optional.of(course));
        when(instructors.lockById(2L)).thenReturn(Optional.of(instructor));
        when(instructors.existsById(2L)).thenReturn(true);
        when(availabilities.findByInstructor_NumInstructor(2L)).thenReturn(List.of(availability));
    }

    private Requests.Slot slotInput(LocalDateTime start, LocalDateTime end) {
        Requests.Slot request = new Requests.Slot();
        request.setCourseId(1L);
        request.setInstructorId(2L);
        request.setStartTime(start);
        request.setEndTime(end);
        request.setMaxCapacity(6);
        return request;
    }

    private static PlanningSlot slot(Long id, LocalDateTime start, LocalDateTime end, SlotStatus status) {
        PlanningSlot slot = new PlanningSlot();
        slot.setId(id);
        slot.setStartTime(start);
        slot.setEndTime(end);
        slot.setStatus(status);
        return slot;
    }
}
