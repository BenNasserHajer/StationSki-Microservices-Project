package tn.univ.skier_microservice.services;

import tn.univ.skier_microservice.entities.*;
import org.springframework.data.domain.Page;

import java.util.List;

public interface ISkierServices {
    Skier updateSkier(Skier skier);
    Page<Skier> search(String name, String city, int page, int size);

	List<Skier> retrieveAllSkiers();

	Skier  addSkier(Skier  skier);

	Skier assignSkierToSubscription(Long numSkier, Long numSubscription);


	void removeSkier (Long numSkier);

	Skier retrieveSkier (Long numSkier);


	Skier assignSkierToPiste(Long numSkieur, Long numPiste);

	List<Skier> retrieveSkiersBySubscriptionType(TypeSubscription typeSubscription);

}
