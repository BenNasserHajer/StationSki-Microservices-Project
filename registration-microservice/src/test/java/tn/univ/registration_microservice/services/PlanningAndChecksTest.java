package tn.univ.registration_microservice.services;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tn.univ.registration_microservice.dto.Requests;
import tn.univ.registration_microservice.entities.*;
import tn.univ.registration_microservice.repositories.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Règles du planning et validations communes, sans Spring ni base de données. */
class PlanningAndChecksTest {

    @Test
    void adjacentLessonsDoNotOverlap() {
        LocalDateTime start = LocalDate.of(2027, 1, 1).atTime(9, 0);
        assertFalse(TimeRanges.overlaps(start, start.plusHours(1), start.plusHours(1), start.plusHours(2)));
        assertTrue(TimeRanges.overlaps(start, start.plusHours(1), start.plusMinutes(30), start.plusHours(2)));
    }

    @Test
    void checksRejectInvalidValues() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> Checks.id(0L)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> Checks.text("  ", "Nom")).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> Checks.money(new BigDecimal("10.123"))).getStatus());
        assertDoesNotThrow(() -> Checks.money(new BigDecimal("10.12")));
        assertDoesNotThrow(() -> Checks.id(1L));
    }

    @Test
    void businessExceptionCarriesItsHttpStatus() {
        assertEquals(HttpStatus.NOT_FOUND, BusinessException.missing("Cours").getStatus());
        assertEquals(HttpStatus.CONFLICT, BusinessException.conflict("Conflit").getStatus());
    }

    @Test
    void planningRejectsOverlappingInstructorAppointments() {
        PlanningSlotRepository slots = mock(PlanningSlotRepository.class);
        InstructorAvailabilityRepository availability = mock(InstructorAvailabilityRepository.class);
        IInstructorRepository instructors = mock(IInstructorRepository.class);
        ICourseRepository courses = mock(ICourseRepository.class);
        PlanningServicesImpl service = new PlanningServicesImpl(slots, availability, instructors, courses,
                mock(IRegistrationRepository.class));

        LocalDate day = LocalDate.now().plusDays(2);
        Course course = new Course();
        course.setNumCourse(1L);
        course.setTypeCourse(TypeCourse.COLLECTIVE_ADULT);
        Instructor instructor = new Instructor();
        instructor.setNumInstructor(1L);
        instructor.setCourses(new HashSet<>(Collections.singletonList(course)));
        InstructorAvailability a = new InstructorAvailability();
        a.setInstructor(instructor);
        a.setDayOfWeek(day.getDayOfWeek());
        a.setValidFrom(day);
        a.setValidUntil(day);
        a.setStartTime(LocalTime.of(8, 0));
        a.setEndTime(LocalTime.of(18, 0));
        PlanningSlot existing = new PlanningSlot();
        existing.setId(5L);
        existing.setInstructor(instructor);
        existing.setStatus(SlotStatus.OPEN);
        existing.setStartTime(day.atTime(10, 0));
        existing.setEndTime(day.atTime(12, 0));
        when(courses.lockById(1L)).thenReturn(Optional.of(course));
        when(instructors.lockById(1L)).thenReturn(Optional.of(instructor));
        when(instructors.existsById(1L)).thenReturn(true);
        when(availability.findByInstructor_NumInstructor(1L)).thenReturn(Collections.singletonList(a));
        when(slots.findAll()).thenReturn(Collections.singletonList(existing));

        Requests.Slot input = new Requests.Slot();
        input.setCourseId(1L);
        input.setInstructorId(1L);
        input.setMaxCapacity(6);
        input.setStartTime(day.atTime(11, 0));
        input.setEndTime(day.atTime(13, 0));

        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.create(input)).getStatus());
        verify(slots, never()).save(any(PlanningSlot.class));
    }
}
