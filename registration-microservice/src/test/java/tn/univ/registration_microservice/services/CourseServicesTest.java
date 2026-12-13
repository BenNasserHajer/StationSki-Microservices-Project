package tn.univ.registration_microservice.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import tn.univ.registration_microservice.entities.*;
import tn.univ.registration_microservice.repositories.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseServicesTest {
    @Mock private ICourseRepository courses;
    @Mock private IRegistrationRepository registrations;
    @Mock private PlanningSlotRepository slots;
    @Mock private IInstructorRepository instructors;
    @InjectMocks private CourseServicesImpl service;

    @Test
    void shouldRetrieveAllCourses() {
        List<Course> expected = List.of(course(1L));
        when(courses.findAll()).thenReturn(expected);

        assertSame(expected, service.retrieveAllCourses());
    }

    @Test
    void shouldAddCourseAndInitializeRegistrations() {
        Course input = course(null);
        when(courses.save(input)).thenReturn(input);

        assertSame(input, service.addCourse(input));
        assertNotNull(input.getRegistrations());
        verify(courses).save(input);
    }

    @Test
    void shouldRejectCourseWithAnExistingId() {
        BusinessException error = assertThrows(BusinessException.class, () -> service.addCourse(course(1L)));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(courses);
    }

    @Test
    void shouldRejectCourseWithInvalidPrice() {
        Course input = course(null);
        input.setPrice(-1f);

        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.addCourse(input)).getStatus());
        verify(courses, never()).save(any(Course.class));
    }

    @Test
    void shouldUpdateMutableCourseFields() {
        Course current = course(1L);
        Course input = course(1L);
        input.setPrice(75f);
        input.setTimeSlot(90);
        when(courses.lockById(1L)).thenReturn(Optional.of(current));
        when(registrations.existsByCourse_NumCourse(1L)).thenReturn(false);
        when(slots.existsByCourse_NumCourse(1L)).thenReturn(false);
        when(courses.save(current)).thenReturn(current);

        assertSame(current, service.updateCourse(input));
        assertEquals(75f, current.getPrice());
        assertEquals(90, current.getTimeSlot());
        verify(courses).save(current);
    }

    @Test
    void shouldRejectUpdateWhenCourseDoesNotExist() {
        Course input = course(1L);
        when(courses.lockById(1L)).thenReturn(Optional.empty());

        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(BusinessException.class, () -> service.updateCourse(input)).getStatus());
        verify(courses, never()).save(any(Course.class));
    }

    @Test
    void shouldRejectChangingImmutableFieldsOnPlannedCourse() {
        Course current = course(1L);
        Course input = course(1L);
        input.setTypeCourse(TypeCourse.INDIVIDUAL);
        when(courses.lockById(1L)).thenReturn(Optional.of(current));
        when(registrations.existsByCourse_NumCourse(1L)).thenReturn(true);

        assertEquals(HttpStatus.CONFLICT,
                assertThrows(BusinessException.class, () -> service.updateCourse(input)).getStatus());
        verify(courses, never()).save(any(Course.class));
    }

    @Test
    void shouldRetrieveCourseAndRejectInvalidOrMissingIds() {
        Course expected = course(1L);
        when(courses.findById(1L)).thenReturn(Optional.of(expected));

        assertSame(expected, service.retrieveCourse(1L));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.retrieveCourse(0L)).getStatus());
        when(courses.findById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(BusinessException.class, () -> service.retrieveCourse(2L)).getStatus());
    }

    @Test
    void shouldRemoveUnassociatedCourse() {
        Course expected = course(1L);
        when(courses.findById(1L)).thenReturn(Optional.of(expected));
        when(registrations.existsByCourse_NumCourse(1L)).thenReturn(false);
        when(slots.existsByCourse_NumCourse(1L)).thenReturn(false);
        when(instructors.findByCourses_NumCourse(1L)).thenReturn(Collections.emptyList());

        service.removeCourse(1L);

        verify(courses).delete(expected);
    }

    @Test
    void shouldRejectRemovingCourseWithRegistrations() {
        when(courses.findById(1L)).thenReturn(Optional.of(course(1L)));
        when(registrations.existsByCourse_NumCourse(1L)).thenReturn(true);

        assertEquals(HttpStatus.CONFLICT,
                assertThrows(BusinessException.class, () -> service.removeCourse(1L)).getStatus());
        verify(courses, never()).delete(any(Course.class));
    }

    @Test
    void shouldSearchCoursesByOptionalFilters() {
        Course matching = course(1L);
        Course other = course(2L);
        other.setLevel(2);
        when(courses.findAll()).thenReturn(Arrays.asList(matching, other));

        assertEquals(Collections.singletonList(matching),
                service.search(TypeCourse.COLLECTIVE_ADULT, Support.SKI, 1));
        assertEquals(2, service.search(null, null, null).size());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.search(null, null, 0)).getStatus());
    }

    @Test
    void shouldReturnRegistrationsAndCountDistinctActiveParticipants() {
        Course course = course(1L);
        when(courses.findById(1L)).thenReturn(Optional.of(course));
        Registration first = registration(10L, false);
        Registration duplicate = registration(10L, false);
        Registration cancelled = registration(20L, true);
        when(registrations.findByCourse_NumCourse(1L)).thenReturn(List.of(first, duplicate, cancelled));

        assertEquals(3, service.registrations(1L).size());
        assertEquals(1L, service.participants(1L));
    }

    @Test
    void shouldReturnInstructorsForExistingCourse() {
        when(courses.findById(1L)).thenReturn(Optional.of(course(1L)));
        List<Instructor> expected = List.of(new Instructor());
        when(instructors.findByCourses_NumCourse(1L)).thenReturn(expected);

        assertSame(expected, service.instructors(1L));
    }

    private static Course course(Long id) {
        Course course = new Course();
        course.setNumCourse(id);
        course.setLevel(1);
        course.setTypeCourse(TypeCourse.COLLECTIVE_ADULT);
        course.setSupport(Support.SKI);
        course.setPrice(50f);
        course.setTimeSlot(60);
        return course;
    }

    private static Registration registration(Long skierId, boolean cancelled) {
        Registration registration = new Registration();
        registration.setSkierId(skierId);
        registration.setCancelled(cancelled);
        return registration;
    }
}
