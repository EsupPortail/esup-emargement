package org.esupportail.emargement.repositories;

import java.util.List;
import java.util.Optional;

import org.esupportail.emargement.domain.Context;
import org.esupportail.emargement.domain.TagTransfert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TagTransfertRepository extends JpaRepository<TagTransfert, Long>{

	@Query("select t from TagTransfert t where t.isManual = true and t.context = :context order by t.libelleTag")
	List<TagTransfert> findAllManualByContext(@Param("context") Context context);

	List<TagTransfert> findAllByContext(Context context);

	Page<TagTransfert> findAllByContext(Context context, Pageable pageable);

	Optional<TagTransfert> findByIdAndContext(Long id, Context context);
}
