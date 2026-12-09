package tn.univ.registration_microservice.repositories;
import tn.univ.registration_microservice.entities.PlanningSlot;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
public interface PlanningSlotRepository extends JpaRepository<PlanningSlot, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PlanningSlot s where s.id = :id")
    Optional<PlanningSlot> lockById(@Param("id") Long id);
    boolean existsByCourse_NumCourse(Long id);
    boolean existsByInstructor_NumInstructor(Long id);
}
