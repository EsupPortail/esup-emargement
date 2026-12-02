package org.esupportail.emargement.repositories;

import org.esupportail.emargement.domain.TagTransfertStatut;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TagTransfertStatutRepository extends JpaRepository<TagTransfertStatut, String>{
    
    Optional<TagTransfertStatut> findByLibelle(String libelle);
}
