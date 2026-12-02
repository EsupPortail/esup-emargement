package org.esupportail.emargement.repositories;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.esupportail.emargement.domain.Context;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.domain.TagTransfert;
import org.esupportail.emargement.domain.TagTransfertEtudiantSession;
import org.esupportail.emargement.domain.TagTransfertStatut;
import org.esupportail.emargement.domain.UserApp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TagTransfertEtudiantSessionRepository extends JpaRepository<TagTransfertEtudiantSession, Long>{

	List<TagTransfertEtudiantSession> findByContext(Context context);
	List<TagTransfertEtudiantSession> findByTagTransfert(TagTransfert tagTransfert);
	boolean existsByTagTransfert(TagTransfert tagTransfert);
	List<TagTransfertEtudiantSession> findByTagTransfertStatut(TagTransfertStatut tagTransfertStatut);
	List<TagTransfertEtudiantSession> findByTagCheck(TagCheck tagCheck);
	List<TagTransfertEtudiantSession> findByTagCheckIn(List<TagCheck> tagChecks);

	@Query("select t from TagTransfertEtudiantSession t "
			+ "left join fetch t.tagTransfert tt "
			+ "left join fetch t.tagTransfertStatut "
			+ "where t.tagCheck.id in :tagCheckIds "
			+ "order by tt.libelleTag")
	List<TagTransfertEtudiantSession> findWithTagTransfertByTagCheckIdIn(@Param("tagCheckIds") Collection<Long> tagCheckIds);

	@Query("select t from TagTransfertEtudiantSession t "
			+ "left join fetch t.tagTransfertStatut "
			+ "where t.tagTransfert.id = :tagTransfertId and t.tagCheck.id in :tagCheckIds")
	List<TagTransfertEtudiantSession> findByTagTransfertIdAndTagCheckIdIn(@Param("tagTransfertId") Long tagTransfertId, @Param("tagCheckIds") Collection<Long> tagCheckIds);

	@Query("SELECT t FROM TagTransfertEtudiantSession t "
     + "LEFT JOIN FETCH t.tagTransfertStatut "
     + "INNER JOIN FETCH t.tagCheck tc "
     + "WHERE t.tagTransfert.id = :tagTransfertId "
     + "AND tc.id IN :tagCheckIds "
     + "AND (tc.tagChecker IS NOT NULL OR tc.absence IS NOT NULL)")
	List<TagTransfertEtudiantSession> findTagCheckWithEmargementValid(@Param("tagTransfertId") Long tagTransfertId, @Param("tagCheckIds") Collection<Long> tagCheckIds);

	@Modifying
	@Query("update TagTransfertEtudiantSession t "
			+ "set t.tagTransfertStatut = :nouveauStatut, t.dateModif = :dateModif, t.userModif = :userModif "
			+ "where t.tagTransfert.id = :tagTransfertId "
			+ "and t.tagCheck.id in :tagCheckIds "
			+ "and t.tagTransfertStatut.id = :statutAttendu")
	int updateStatutByTagTransfertIdAndTagCheckIdIn(@Param("tagTransfertId") Long tagTransfertId,
			@Param("tagCheckIds") Collection<Long> tagCheckIds,
			@Param("statutAttendu") String statutAttendu,
			@Param("nouveauStatut") TagTransfertStatut nouveauStatut,
			@Param("dateModif") LocalDateTime dateModif,
			@Param("userModif") UserApp userModif);

	@Modifying
	@Query("update TagTransfertEtudiantSession t "
			+ "set t.tagTransfertStatut = :nouveauStatut, t.dateModif = :dateModif, t.userModif = :userModif "
			+ "where t.tagCheck.id in :tagCheckIds "
			+ "and t.tagTransfertStatut.id = :statutAttendu")
	int updateStatutByTagCheckIdIn(@Param("tagCheckIds") Collection<Long> tagCheckIds,
			@Param("statutAttendu") String statutAttendu,
			@Param("nouveauStatut") TagTransfertStatut nouveauStatut,
			@Param("dateModif") LocalDateTime dateModif,
			@Param("userModif") UserApp userModif);
}
