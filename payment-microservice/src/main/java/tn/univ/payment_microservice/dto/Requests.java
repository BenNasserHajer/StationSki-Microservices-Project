package tn.univ.payment_microservice.dto;

import tn.univ.payment_microservice.entities.*;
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
    public static class PaymentInput {
        private Long skierId;
        private Long subscriptionId;
        private BigDecimal amount;
        private PaymentMethod method;
        private String transactionReference;
    }
    @Getter @Setter
    public static class PaymentState {
        private PaymentStatus status;
    }
    @Getter @Setter
    public static class RefundInput {
        private BigDecimal amount;
        private String reason;
    }
}
