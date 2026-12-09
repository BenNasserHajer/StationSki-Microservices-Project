package tn.univ.skier_microservice.controllers;

import tn.univ.skier_microservice.entities.Piste;
import tn.univ.skier_microservice.dto.Requests;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.univ.skier_microservice.services.*;
import tn.univ.skier_microservice.entities.*;


import java.util.List;

@Tag(name = "\uD83C\uDFBF Piste Management")
@RestController
@RequestMapping("/piste")
@RequiredArgsConstructor
public class PisteRestController {

    private final IPisteServices pisteServices;

    @Operation(summary = "Modifier une piste")
    @PutMapping("/update")
    public Piste update(@RequestBody Requests.PisteInput input) { return pisteServices.updatePiste(input.toEntity()); }

    @Operation(summary = "Filtrer les pistes par couleur / difficulté")
    @GetMapping("/search")
    public List<Piste> search(@RequestParam(required = false) Color color) { return pisteServices.search(color); }

    @Operation(summary = "Consulter les skieurs affectés à une piste")
    @GetMapping("/{id}/skiers")
    public java.util.Set<Skier> skiers(@PathVariable Long id) { return pisteServices.skiers(id); }

    @Operation(description = "Add Piste")
    @PostMapping("/add")
    public Piste addPiste(@RequestBody Requests.PisteInput input){
        return pisteServices.addPiste(input.toEntity());
    }
    @Operation(description = "Retrieve all Pistes")
    @GetMapping("/all")
    public List<Piste> getAllPistes(){
        return pisteServices.retrieveAllPistes();
    }

    @Operation(description = "Retrieve Piste by Id")
    @GetMapping("/get/{id-piste}")
    public Piste getById(@PathVariable("id-piste") Long numPiste){
        return pisteServices.retrievePiste(numPiste);
    }

    @Operation(description = "Delete Piste by Id")
    @DeleteMapping("/delete/{id-piste}")
    public void deleteById(@PathVariable("id-piste") Long numPiste){
        pisteServices.removePiste(numPiste);
    }


}
