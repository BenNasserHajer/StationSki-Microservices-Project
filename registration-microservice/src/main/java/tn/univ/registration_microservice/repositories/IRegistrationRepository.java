package tn.univ.registration_microservice.repositories;

import tn.univ.registration_microservice.entities.*;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
@Repository

public interface IRegistrationRepository extends org.springframework.data.jpa.repository.JpaRepository<Registration, Long> {
    List<Registration> findBySkierId(Long skierId);
    List<Registration> findByCourse_NumCourse(Long courseId);
    List<Registration> findByPlanningSlot_Id(Long slotId);
    long countByPlanningSlot_Id(Long slotId);
    boolean existsBySkierId(Long skierId);
    boolean existsByCourse_NumCourse(Long courseId);

    List<Registration> findByCourseNumCourse(Long courseId);
    List<Registration> findByPlanningSlotId(Long slotId);
    long countByPlanningSlotId(Long slotId);
    boolean existsByCourseNumCourse(Long courseId);

    long countByCourseAndNumWeek(Course course, int numWeek);
    @Query("select distinct reg.numWeek from Instructor ins join ins.courses c, Registration reg " +
            "where reg.course = c and ins.numInstructor = :idIns and c.support = :support and reg.cancelled = false")
    List<Integer> numWeeksCourseOfInstructorBySupport(@Param("idIns") Long numInstructor, @Param("support") Support support);

    @Query("select count(distinct r) from Registration r " +
            "where r.numWeek = ?1 and r.skierId = ?2 and r.course.numCourse = ?3")
    long countDistinctByNumWeekAndSkierIdAndCourse_NumCourse(int numWeek, Long skierId, Long numCourse);

}
