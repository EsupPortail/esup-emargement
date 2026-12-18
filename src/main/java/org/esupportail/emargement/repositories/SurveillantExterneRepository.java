package org.esupportail.emargement.repositories;

import java.util.List;

import org.esupportail.emargement.domain.SurveillantExterne;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SurveillantExterneRepository extends JpaRepository<SurveillantExterne, Long> {

	SurveillantExterne findFirstByContextIdAndEmail(Long contextId, String email);

	SurveillantExterne findFirstByEppn(String eppn);

	List<SurveillantExterne> findByContextIdOrderByNomAscPrenomAsc(Long contextId);
}
