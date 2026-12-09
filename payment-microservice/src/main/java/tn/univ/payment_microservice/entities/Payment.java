package tn.univ.payment_microservice.entities;
import lombok.Getter;
import lombok.Setter;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity @Getter @Setter
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long skierId;
    @Column(nullable = false)
    private Long subscriptionId;
    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal amount;
    private LocalDateTime paymentDate;
    private LocalDateTime paidAt;
    @Enumerated(EnumType.STRING)
    private PaymentMethod method;
    @Enumerated(EnumType.STRING)
    private PaymentStatus status;
    @Column(unique = true)
    private String transactionReference;
    @Column(nullable = false, unique = true)
    private String receiptNumber;
    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal refundedAmount = BigDecimal.ZERO;
}
