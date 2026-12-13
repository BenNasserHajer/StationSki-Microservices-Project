package tn.univ.registration_microservice.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import tn.univ.registration_microservice.entities.*;
import tn.univ.registration_microservice.repositories.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InstructorServicesTest {
    @Mock private IInstructorRepository instructors;
    @Mock private ICourseRepository courses;
    @Mock private PlanningSlotRepository slots;
    @Mock private InstructorAvailabilityRepository availabilities;
    @InjectMocks private InstructorServicesImpl service;

    @Test
    void shouldAddInstructorWithEmptyCourseSet() {
        Instructor input = instructor(null);
        when(instructors.save(input)).thenReturn(input);

        assertSame(input, service.addInstructor(input));
        assertNotNull(input.getCourses());
        assertTrue(input.getCourses().isEmpty());
    }

    @Test
    void shouldRejectInvalidInstructorAndPreassignedCourses() {
        Instructor existingId = instructor(1L);
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.addInstructor(existingId)).getStatus());

        Instructor invalid = instructor(null);
        invalid.setFirstName(" ");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.addInstructor(invalid)).getStatus());

        Instructor preassigned = instructor(null);
        preassigned.setCourses(Set.of(new Course()));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.addInstructor(preassigned)).getStatus());
        verify(instructors, never()).save(any(Instructor.class));
    }

    @Test
    void shouldRetrieveAllAndUpdateInstructor() {
        Instructor expected = instructor(1L);
        when(instructors.findAll()).thenReturn(List.of(expected));
        assertSame(instructors.findAll(), service.retrieveAllInstructors());

        Instructor update = instructor(1L);
        update.setFirstName("Lea");
        when(instructors.findById(1L)).thenReturn(Optional.of(expected));
        when(instructors.save(expected)).thenReturn(expected);
        assertSame(expected, service.updateInstructor(update));
        assertEquals("Lea", expected.getFirstName());
    }

    @Test
    void shouldRejectMissingInstructorAndInvalidId() {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.retrieveInstructor(0L)).getStatus());
        when(instructors.findById(8L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(BusinessException.class, () -> service.retrieveInstructor(8L)).getStatus());
    }

    @Test
    void shouldAssignCourseToInstructor() {
        Course course = course(2L);
        Instructor instructor = instructor(1L);
        when(courses.lockById(2L)).thenReturn(Optional.of(course));
        when(instructors.findById(1L)).thenReturn(Optional.of(instructor));
        when(instructors.findByCourses_NumCourse(2L)).thenReturn(Collections.emptyList());
        when(instructors.save(instructor)).thenReturn(instructor);

        assertSame(instructor, service.assignCourse(1L, 2L));
        assertTrue(instructor.getCourses().contains(course));
    }

    @Test
    void shouldRejectCourseAssignmentWhenCourseMissingOrAlreadyAssigned() {
        when(courses.lockById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(BusinessException.class, () -> service.assignCourse(1L, 2L)).getStatus());

        when(courses.lockById(2L)).thenReturn(Optional.of(course(2L)));
        when(instructors.findById(1L)).thenReturn(Optional.of(instructor(1L)));
        when(instructors.findByCourses_NumCourse(2L)).thenReturn(List.of(instructor(3L)));
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(BusinessException.class, () -> service.assignCourse(1L, 2L)).getStatus());
    }

    @Test
    void shouldUnassignCourseWithoutFutureSlot() {
        Course course = course(2L);
        Instructor instructor = instructor(1L);
        instructor.getCourses().add(course);
        when(courses.lockById(2L)).thenReturn(Optional.of(course));
        when(instructors.findById(1L)).thenReturn(Optional.of(instructor));
        when(slots.findAll()).thenReturn(Collections.emptyList());
        when(instructors.save(instructor)).thenReturn(instructor);

        assertSame(instructor, service.unassignCourse(1L, 2L));
        assertFalse(instructor.getCourses().contains(course));
    }

    @Test
    void shouldRejectUnassignmentWithFutureSlotOrMissingAssociation() {
        Course course = course(2L);
        Instructor instructor = instructor(1L);
        instructor.getCourses().add(course);
        PlanningSlot future = new PlanningSlot();
        future.setCourse(course);
        future.setInstructor(instructor);
        future.setStatus(SlotStatus.OPEN);
        future.setEndTime(LocalDateTime.now().plusHours(2));
        when(courses.lockById(2L)).thenReturn(Optional.of(course));
        when(instructors.findById(1L)).thenReturn(Optional.of(instructor));
        when(slots.findAll()).thenReturn(List.of(future));

        assertEquals(HttpStatus.CONFLICT,
                assertThrows(BusinessException.class, () -> service.unassignCourse(1L, 2L)).getStatus());
        future.setStatus(SlotStatus.CANCELLED);
        instructor.getCourses().clear();
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(BusinessException.class, () -> service.unassignCourse(1L, 2L)).getStatus());
        verify(instructors, never()).save(any(Instructor.class));
    }

    @Test
    void shouldRemoveUnassociatedInstructorAndRejectLinkedOne() {
        Instructor instructor = instructor(1L);
        when(instructors.findById(1L)).thenReturn(Optional.of(instructor));
        when(slots.existsByInstructor_NumInstructor(1L)).thenReturn(false);
        when(availabilities.existsByInstructor_NumInstructor(1L)).thenReturn(false);

        service.removeInstructor(1L);
        verify(instructors).delete(instructor);

        instructor.getCourses().add(course(2L));
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(BusinessException.class, () -> service.removeInstructor(1L)).getStatus());
    }

    @Test
    void shouldReturnInstructorCoursesAndSearchByName() {
        Instructor matched = instructor(1L);
        matched.setFirstName("Amina");
        matched.setLastName("Ben Ali");
        Course course = course(2L);
        matched.getCourses().add(course);
        Instructor other = instructor(3L);
        when(instructors.findById(1L)).thenReturn(Optional.of(matched));
        when(instructors.findAll()).thenReturn(List.of(matched, other));

        assertEquals(Set.of(course), service.courses(1L));
        assertEquals(List.of(matched), service.search("AMINA BEN"));
        assertTrue(service.search("absent").isEmpty());
    }

    @Test
    void shouldCreateInstructorAndAssignCourse() {
        Instructor input = instructor(null);
        Instructor saved = instructor(1L);
        Course course = course(2L);
        when(instructors.save(any(Instructor.class))).thenReturn(saved);
        when(courses.lockById(2L)).thenReturn(Optional.of(course));
        when(instructors.findById(1L)).thenReturn(Optional.of(saved));
        when(instructors.findByCourses_NumCourse(2L)).thenReturn(Collections.emptyList());

        assertSame(saved, service.addInstructorAndAssignToCourse(input, 2L));
        assertTrue(saved.getCourses().contains(course));
    }

    private static Instructor instructor(Long id) {
        Instructor instructor = new Instructor();
        instructor.setNumInstructor(id);
        instructor.setFirstName("Nour");
        instructor.setLastName("Test");
        instructor.setDateOfHire(LocalDate.now().minusYears(1));
        instructor.setCourses(new HashSet<>());
        return instructor;
    }

    private static Course course(Long id) {
        Course course = new Course();
        course.setNumCourse(id);
        return course;
    }
}
