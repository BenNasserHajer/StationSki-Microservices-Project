package tn.univ.payment_microservice.clients;

import java.time.LocalDate;

/** Copie minimale d'un abonnement, reçue du skier-microservice. */
public record SubscriptionDto(Long numSub, LocalDate startDate, LocalDate endDate, Float price, String typeSub) { }
