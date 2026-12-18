package org.esupportail.emargement.repositories;

import java.util.List;

import org.esupportail.emargement.domain.InvitationExterne;
import org.esupportail.emargement.domain.SurveillantExterne;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InvitationExterneRepository extends JpaRepository<InvitationExterne, Long> {

	InvitationExterne findFirstByTokenHash(String tokenHash);

	List<InvitationExterne> findBySurveillantOrderByDateCreationDesc(SurveillantExterne surveillant);
}
