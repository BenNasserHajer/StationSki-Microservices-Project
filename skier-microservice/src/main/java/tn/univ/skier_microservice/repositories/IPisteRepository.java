package tn.univ.skier_microservice.repositories;

import tn.univ.skier_microservice.entities.Piste;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IPisteRepository extends JpaRepository<Piste, Long> {

}
