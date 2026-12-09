package tn.univ.skier_microservice.dto;

import tn.univ.skier_microservice.entities.*;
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
    public static class PisteInput {
        private Long numPiste;
        private String namePiste;
        private Color color;
        private int length;
        private int slope;

        public Piste toEntity() {
            Piste piste = new Piste();
            piste.setNumPiste(numPiste);
            piste.setNamePiste(namePiste);
            piste.setColor(color);
            piste.setLength(length);
            piste.setSlope(slope);
            return piste;
        }
    }

    @Getter @Setter
    public static class SkierInput {
        private Long numSkier;
        private String firstName;
        private String lastName;
        private LocalDate dateOfBirth;
        private String city;
        private SubscriptionInput subscription;

        public Skier toEntity() {
            Skier skier = new Skier();
            skier.setNumSkier(numSkier);
            skier.setFirstName(firstName);
            skier.setLastName(lastName);
            skier.setDateOfBirth(dateOfBirth);
            skier.setCity(city);
            if (subscription != null) {
                skier.setSubscription(subscription.toEntity());
            }
            return skier;
        }
    }

    @Getter @Setter
    public static class SubscriptionInput {
        private Long numSub;
        private LocalDate startDate;
        private LocalDate endDate;
        private Float price;
        private TypeSubscription typeSub;

        public Subscription toEntity() {
            Subscription subscriptionEntity = new Subscription();
            subscriptionEntity.setNumSub(numSub);
            subscriptionEntity.setStartDate(startDate);
            subscriptionEntity.setEndDate(endDate);
            subscriptionEntity.setPrice(price);
            subscriptionEntity.setTypeSub(typeSub);
            return subscriptionEntity;
        }
    }
}
