package tn.univ.registration_microservice.services;


import tn.univ.registration_microservice.entities.Course;
import tn.univ.registration_microservice.entities.Instructor;
import tn.univ.registration_microservice.entities.Registration;
import tn.univ.registration_microservice.entities.Support;
import tn.univ.registration_microservice.entities.TypeCourse;

import java.util.List;

public interface ICourseServices {
    void removeCourse(Long id);
    List<Course> search(TypeCourse type, Support support, Integer level);
    List<Registration> registrations(Long id);
    long participants(Long id);
    List<Instructor> instructors(Long id);

    List<Course> retrieveAllCourses();

    Course addCourse(Course course);

    Course updateCourse(Course course);

    Course retrieveCourse(Long numCourse);


}
