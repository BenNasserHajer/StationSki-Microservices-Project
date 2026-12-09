package tn.univ.registration_microservice.dto;

import tn.univ.registration_microservice.entities.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.HashSet;
import java.util.Set;

/** Commands expose identifiers, never writable JPA associations or computed fields. */
public final class Requests {
    private Requests() { }
    @Getter @Setter
    public static class RegistrationInput {
        private Long numRegistration;
        private int numWeek;
        private PlanningSlotReference planningSlot;
    }
    @Getter @Setter
    public static class PlanningSlotReference {
        private Long id;
    }
    @Getter @Setter
    public static class Availability {
        private DayOfWeek dayOfWeek;
        private LocalTime startTime;
        private LocalTime endTime;
        private LocalDate validFrom;
        private LocalDate validUntil;
    }
    @Getter @Setter
    public static class Slot {
        private Long courseId;
        private Long instructorId;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Integer maxCapacity;
    }
    @Getter @Setter
    public static class CourseInput {
        private Long numCourse;
        private int level;
        private TypeCourse typeCourse;
        private Support support;
        private Float price;
        private int timeSlot;

        public Course toEntity() {
            Course course = new Course();
            course.setNumCourse(numCourse);
            course.setLevel(level);
            course.setTypeCourse(typeCourse);
            course.setSupport(support);
            course.setPrice(price);
            course.setTimeSlot(timeSlot);
            return course;
        }
    }

    @Getter @Setter
    public static class InstructorInput {
        private Long numInstructor;
        private String firstName;
        private String lastName;
        private LocalDate dateOfHire;
        private Set<CourseReference> courses;

        public Instructor toEntity() {
            Instructor instructor = new Instructor();
            instructor.setNumInstructor(numInstructor);
            instructor.setFirstName(firstName);
            instructor.setLastName(lastName);
            instructor.setDateOfHire(dateOfHire);
            if (courses != null) {
                Set<Course> courseEntities = new HashSet<>();
                for (CourseReference course : courses) {
                    courseEntities.add(course.toEntity());
                }
                instructor.setCourses(courseEntities);
            }
            return instructor;
        }
    }

    @Getter @Setter
    public static class CourseReference {
        private Long numCourse;

        public Course toEntity() {
            Course course = new Course();
            course.setNumCourse(numCourse);
            return course;
        }
    }
}
