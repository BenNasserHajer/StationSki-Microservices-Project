package tn.univ.payment_microservice.cqrs;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** MODÈLE DE LECTURE : table MySQL "payment_view", mise à jour à partir des événements. */
@Entity
@Table(name = "payment_view")
@Getter @Setter @NoArgsConstructor
public class PaymentView {
    @Id
    private String paymentId;
    private Long skierId;
    private Long subscriptionId;
    private double amount;
    private String method;
    private String recordedAt;
}
