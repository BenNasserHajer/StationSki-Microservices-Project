package tn.univ.registration_microservice.clients;

import java.time.LocalDate;

/** Copie minimale d'un skieur, reçue du skier-microservice. */
public record SkierDto(Long numSkier, String firstName, String lastName, LocalDate dateOfBirth, String city) { }
