package org.esupportail.emargement.repositories;

import java.time.LocalDate;
import java.util.List;

import org.esupportail.emargement.domain.StatConnexion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le paramètre :context des requêtes de lecture est un motif "like" : "%" pour tous les contextes,
 * ou la clé exacte d'un contexte (caractères % _ échappés avec !).
 */
@Repository
public interface StatConnexionRepository extends JpaRepository<StatConnexion, Long> {

	@Transactional
	@Modifying
	@Query("update StatConnexion s set s.nb = s.nb + 1 where s.jour = :jour and s.context = :context "
			+ "and s.browser = :browser and s.browserMajor = :browserMajor and s.os = :os and s.osMajor = :osMajor "
			+ "and s.deviceType = :deviceType")
	int incrementer(@Param("jour") LocalDate jour, @Param("context") String context,
			@Param("browser") String browser, @Param("browserMajor") String browserMajor, @Param("os") String os,
			@Param("osMajor") String osMajor, @Param("deviceType") String deviceType);

	@Query("select s.browser, s.browserMajor, sum(s.nb) from StatConnexion s where s.jour >= :debut and s.jour < :fin "
			+ "and s.context like :context escape '!' group by s.browser, s.browserMajor")
	List<Object[]> countByBrowser(@Param("debut") LocalDate debut, @Param("fin") LocalDate fin,
			@Param("context") String context);

	@Query("select s.os, s.osMajor, sum(s.nb) from StatConnexion s where s.jour >= :debut and s.jour < :fin "
			+ "and s.context like :context escape '!' group by s.os, s.osMajor")
	List<Object[]> countByOs(@Param("debut") LocalDate debut, @Param("fin") LocalDate fin,
			@Param("context") String context);

	@Query("select s.deviceType, sum(s.nb) from StatConnexion s where s.jour >= :debut and s.jour < :fin "
			+ "and s.context like :context escape '!' group by s.deviceType order by sum(s.nb) desc")
	List<Object[]> countByDeviceType(@Param("debut") LocalDate debut, @Param("fin") LocalDate fin,
			@Param("context") String context);

	@Query("select distinct s.context from StatConnexion s order by s.context")
	List<String> findDistinctContexts();

	@Transactional
	@Modifying
	@Query("delete from StatConnexion s where s.jour < :avant")
	int purgerAvant(@Param("avant") LocalDate avant);
}
