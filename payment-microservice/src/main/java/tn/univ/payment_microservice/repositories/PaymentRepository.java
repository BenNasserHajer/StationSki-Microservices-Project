package tn.univ.payment_microservice.repositories;
import tn.univ.payment_microservice.entities.Payment;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> lockById(@Param("id") Long id);
    List<Payment> findBySkierId(Long id);
    List<Payment> findBySubscriptionId(Long id);
    boolean existsBySkierId(Long id);
    boolean existsBySubscriptionId(Long id);
    boolean existsByTransactionReference(String reference);
}
