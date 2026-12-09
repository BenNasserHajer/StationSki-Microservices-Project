package tn.univ.payment_microservice.repositories;
import tn.univ.payment_microservice.entities.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByPayment_Id(Long id);
}
