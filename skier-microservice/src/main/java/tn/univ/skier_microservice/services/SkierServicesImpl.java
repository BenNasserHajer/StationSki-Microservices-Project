package tn.univ.skier_microservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tn.univ.skier_microservice.entities.*;
import tn.univ.skier_microservice.repositories.*;
import tn.univ.skier_microservice.clients.*;

import java.util.HashSet;
import java.util.List;

@RequiredArgsConstructor
@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class SkierServicesImpl implements ISkierServices {
    private static final String SKIER_RESOURCE = "Skieur";

    private final ISkierRepository skierRepository;

    private final IPisteRepository pisteRepository;

    private final ISubscriptionRepository subscriptionRepository;
    private final ISubscriptionServices subscriptionServices;
    private final ResilientRegistrationClient registrationClient;
    private final ResilientPaymentClient paymentClient;


    @Override
    @Transactional(readOnly = true, isolation = Isolation.READ_COMMITTED)
    public List<Skier> retrieveAllSkiers() {
        return skierRepository.findAll();
    }

    @Override
    public Skier addSkier(Skier skier) {
        Checks.require(skier.getNumSkier() == null, "Identifiant généré à la création");
        validate(skier);
        if (skier.getSubscription() != null) {
            Subscription sub = skier.getSubscription();
            if (sub.getNumSub() == null) skier.setSubscription(subscriptionServices.addSubscription(sub));
            else {
                sub = subscriptionServices.retrieveSubscriptionById(sub.getNumSub());
                if (skierRepository.findBySubscription(sub) != null) throw BusinessException.conflict("Abonnement déjà affecté");
                skier.setSubscription(sub);
            }
        }
        skier.setPistes(new HashSet<>());
        return skierRepository.save(skier);
    }

    @Override
    public Skier assignSkierToSubscription(Long numSkier, Long numSubscription) {
        Checks.id(numSkier); Checks.id(numSubscription);
        Skier skier = skierRepository.lockById(numSkier).orElseThrow(() -> BusinessException.missing(SKIER_RESOURCE));
        Subscription subscription = subscriptionRepository.lockById(numSubscription).orElseThrow(() -> BusinessException.missing("Abonnement"));
        Skier owner = skierRepository.findBySubscription(subscription);
        if (owner != null) throw BusinessException.conflict("Abonnement déjà affecté");
        skier.setSubscription(subscription);
        return skierRepository.save(skier);
    }

    @Override
    public void removeSkier(Long numSkier) {
        Skier skier = retrieveSkier(numSkier);
        if (!registrationClient.bySkier(numSkier).isEmpty()
                || !paymentClient.bySkier(numSkier).isEmpty())
            throw BusinessException.conflict("Skieur ayant un historique d'inscription ou de paiement : suppression refusée");
        skierRepository.delete(skier);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.READ_COMMITTED)
    public Skier retrieveSkier(Long numSkier) {
        Checks.id(numSkier);
        return skierRepository.findById(numSkier).orElseThrow(() -> BusinessException.missing(SKIER_RESOURCE));
    }

    @Override
    public Skier assignSkierToPiste(Long numSkieur, Long numPiste) {
        Checks.id(numSkieur); Checks.id(numPiste);
        Skier skier = skierRepository.lockById(numSkieur).orElseThrow(() -> BusinessException.missing(SKIER_RESOURCE));
        Piste piste = pisteRepository.findById(numPiste).orElseThrow(() -> BusinessException.missing("Piste"));
        if (skier.getPistes() == null) skier.setPistes(new HashSet<>());
        if (!skier.getPistes().add(piste)) throw BusinessException.conflict("Skieur déjà affecté à cette piste");

        return skierRepository.save(skier);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.READ_COMMITTED)
    public List<Skier> retrieveSkiersBySubscriptionType(TypeSubscription typeSubscription) {
        Checks.require(typeSubscription != null, "Type d'abonnement requis");
        return skierRepository.findBySubscription_TypeSub(typeSubscription);
    }

    private void validate(Skier skier) {
        Checks.text(skier.getFirstName(), "Prénom"); Checks.text(skier.getLastName(), "Nom"); Checks.text(skier.getCity(), "Ville");
        Checks.require(skier.getDateOfBirth() != null && skier.getDateOfBirth().isBefore(java.time.LocalDate.now()), "Date de naissance passée requise");
    }
    @Override
    public Skier updateSkier(Skier input) {
        validate(input);
        Checks.id(input.getNumSkier());
        Skier current = skierRepository.lockById(input.getNumSkier()).orElseThrow(() -> BusinessException.missing(SKIER_RESOURCE));
        current.setFirstName(input.getFirstName()); current.setLastName(input.getLastName());
        current.setCity(input.getCity()); current.setDateOfBirth(input.getDateOfBirth());
        return skierRepository.save(current);
    }
    @Override
    @Transactional(readOnly = true, isolation = Isolation.READ_COMMITTED)
    public org.springframework.data.domain.Page<Skier> search(String name, String city, int page, int size) {
        Checks.require(page >= 0 && size > 0 && size <= 100, "Pagination invalide (taille 1 à 100)");
        return skierRepository.search(name, city, org.springframework.data.domain.PageRequest.of(page, size));
    }
}
