package tn.univ.payment_microservice.cqrs;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentViewRepository extends JpaRepository<PaymentView, String> {
    List<PaymentView> findBySkierId(Long skierId);
}
