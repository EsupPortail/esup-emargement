package org.esupportail.emargement.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.esupportail.emargement.domain.Context;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.domain.TagTransfert;
import org.esupportail.emargement.domain.TagTransfertEtudiantSession;
import org.esupportail.emargement.domain.TagTransfertStatut;
import org.esupportail.emargement.domain.UserApp;
import org.esupportail.emargement.repositories.TagCheckRepository;
import org.esupportail.emargement.repositories.TagTransfertEtudiantSessionRepository;
import org.esupportail.emargement.repositories.TagTransfertRepository;
import org.esupportail.emargement.repositories.UserAppRepository;
import org.esupportail.emargement.repositories.TagTransfertStatutRepository;
import org.slf4j.Logger;	
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TagTransfertEtudiantSessionService {

	public static final String STATUT_A_TRANSFERER = "ATRANSFERER";

	public static final String STATUT_TRANSFERE = "TRANSFERER";

	public static final String STATUT_ANNULE = "ANNULE";

	public static final String STATUT_TRANSF_AUTRE = "TRANSF_AUTRE";

	private static final int TAILLE_LOT_IN = 1000;

	@Autowired
	TagTransfertEtudiantSessionRepository tagTransfertEtudiantSessionRepository;

	@Autowired
	TagTransfertStatutRepository tagTransfertStatutRepository;

	@Autowired
	TagTransfertRepository tagTransfertRepository;

	@Autowired
	TagCheckRepository tagCheckRepository;

	@Autowired
	UserAppRepository userAppRepository;

	@Autowired
	ContextService contextService;

	@Autowired
	AppliConfigService appliConfigService;

	private final Logger log = LoggerFactory.getLogger(getClass());

	@Transactional
    public TagTransfertEtudiantSession createTagTransfertEtudiantSession(TagCheck tc, TagTransfert tagTransfert, TagTransfertStatut tagTransfertStatut, String contextKey) {
        String currentUser = SecurityContextHolder.getContext().getAuthentication().getName();
        UserApp userApp = userAppRepository.findByEppnAndContextKey(currentUser, contextKey);
		TagTransfertEtudiantSession ttes = buildEntity(tc, tagTransfert, tagTransfertStatut, tc.getContext(), userApp);
		if (ttes != null) {
			return tagTransfertEtudiantSessionRepository.save(ttes);
		}
		return null;
    }

    public TagTransfertEtudiantSession buildEntity(TagCheck tc, TagTransfert tagTransfert, TagTransfertStatut tagTransfertStatut, Context context, UserApp userApp) {
        TagTransfertEtudiantSession ttes = new TagTransfertEtudiantSession();
        ttes.setContext(context);
        ttes.setTagCheck(tc);
        ttes.setTagTransfert(tagTransfert);
        ttes.setTagTransfertStatut(tagTransfertStatut);
        ttes.setDateCreation(LocalDateTime.now());
        ttes.setUserCreation(userApp);
        return ttes; 
    }

    @Transactional
    public int createTagTransfertEtudiantSessions(List<Long> tagCheckIds, Long tagTransfertId) {
        if (tagCheckIds == null || tagCheckIds.isEmpty() || tagTransfertId == null) {
            return 0;
        }

        Context context = contextService.getcurrentContext();
        TagTransfert tagTransfert = tagTransfertRepository.findByIdAndContext(tagTransfertId, context)
                .orElseThrow(() -> new IllegalArgumentException("Tag de transfert " + tagTransfertId + " introuvable"));

        TagTransfertStatut statutATransferer = tagTransfertStatutRepository.findById(STATUT_A_TRANSFERER)
                .orElseThrow(() -> new IllegalStateException("Statut de transfert " + STATUT_A_TRANSFERER + " introuvable en base"));

        String currentUser = SecurityContextHolder.getContext().getAuthentication().getName();
        UserApp userApp = userAppRepository.findByEppnAndContextKey(currentUser, context.getKey());

        List<Long> idsValides = tagCheckRepository.findIdsByIdAndEmargementValidIn(tagCheckIds);
        

        Map<Long, TagTransfertEtudiantSession> existantsParTagCheck = tagTransfertEtudiantSessionRepository
                .findByTagTransfertIdAndTagCheckIdIn(tagTransfertId, idsValides).stream()
                .collect(Collectors.toMap(t -> t.getTagCheck().getId(), Function.identity(), (a, b) -> a));

        List<TagTransfertEtudiantSession> elementsASauvegarder = idsValides.stream()
                .map(tcId -> {
                    TagTransfertEtudiantSession existant = existantsParTagCheck.get(tcId);

                    if (existant == null) {
                        return buildEntity(tagCheckRepository.getReferenceById(tcId), tagTransfert, statutATransferer, context, userApp);
                    }

                    if (!isTransfere(existant)) {
                        existant.setTagTransfertStatut(statutATransferer);
                        existant.setDateModif(LocalDateTime.now());
                        existant.setUserModif(userApp);
                        return existant;
                    }

                    return null; 
                })
                .filter(Objects::nonNull) 
                .collect(Collectors.toList());

        if (!elementsASauvegarder.isEmpty()) {
            tagTransfertEtudiantSessionRepository.saveAll(elementsASauvegarder);
        }

        log.info("{} transfert(s) d'étudiant(s) à transférer vers {}", elementsASauvegarder.size(), tagTransfert.getLibelleTag());
        
        return elementsASauvegarder.size();
    }

    @Transactional
    public int deleteTagTransfertEtudiantSessions(List<Long> tagCheckIds, Long tagTransfertId) {
        if (tagCheckIds == null || tagCheckIds.isEmpty()) {
            return 0;
        }

        List<TagTransfertEtudiantSession> existants = tagTransfertId == null
                ? tagTransfertEtudiantSessionRepository.findWithTagTransfertByTagCheckIdIn(tagCheckIds)
                : tagTransfertEtudiantSessionRepository.findByTagTransfertIdAndTagCheckIdIn(tagTransfertId, tagCheckIds);

        List<TagTransfertEtudiantSession> elementsASupprimer = existants.stream()
                .filter(existant -> !isTransfere(existant))
                .collect(Collectors.toList()); 

        if (!elementsASupprimer.isEmpty()) {
            tagTransfertEtudiantSessionRepository.deleteAllInBatch(elementsASupprimer);
        }

        log.info("{} transfert(s) d'étudiant(s) annulé(s)", elementsASupprimer.size());
        
        return elementsASupprimer.size();
    }

    @Transactional
    public int transfererManuellement(List<Long> tagCheckIds, Long tagTransfertId) {
        if (tagCheckIds == null || tagCheckIds.isEmpty() || tagTransfertId == null) {
            return 0;
        }

        Context context = contextService.getcurrentContext();
        TagTransfert tagTransfert = tagTransfertRepository.findByIdAndContext(tagTransfertId, context)
                .orElseThrow(() -> new IllegalArgumentException("Tag de transfert " + tagTransfertId + " introuvable"));
        if (!tagTransfert.isManual()) {
            throw new IllegalArgumentException("Le tag de transfert " + tagTransfert.getLibelleTag() + " ne peut pas être transféré manuellement");
        }

        TagTransfertStatut statutTransfere = tagTransfertStatutRepository.findById(STATUT_TRANSFERE)
                .orElseThrow(() -> new IllegalStateException("Statut de transfert " + STATUT_TRANSFERE + " introuvable en base"));

        String currentUser = SecurityContextHolder.getContext().getAuthentication().getName();
        UserApp userApp = userAppRepository.findByEppnAndContextKey(currentUser, context.getKey());
        LocalDateTime now = LocalDateTime.now();

        int nb = 0;
        for (int i = 0; i < tagCheckIds.size(); i += TAILLE_LOT_IN) {
            Collection<Long> lot = tagCheckIds.subList(i, Math.min(i + TAILLE_LOT_IN, tagCheckIds.size()));
            nb += tagTransfertEtudiantSessionRepository.updateStatutByTagTransfertIdAndTagCheckIdIn(
                    tagTransfertId, lot, STATUT_A_TRANSFERER, statutTransfere, now, userApp);
        }

        log.info("{} transfert(s) d'étudiant(s) transféré(s) manuellement vers {}", nb, tagTransfert.getLibelleTag());

        return nb;
    }

    private int updateStatutBatch(Collection<Long> ids, String statutAttendu, String nouveauStatutId,
        LocalDateTime now) {
        if (isVide(ids)) {
            return 0;
        }
        Optional<TagTransfertStatut> nouveauStatut = tagTransfertStatutRepository.findById(nouveauStatutId);
        if (nouveauStatut.isEmpty()) {
            log.error("Statut de transfert {} introuvable en base : passage de {} à {} ignoré", nouveauStatutId, statutAttendu, nouveauStatutId);
            return 0;
        }

        List<Long> liste = new ArrayList<>(ids);
        int nb = 0;
        for (int i = 0; i < liste.size(); i += TAILLE_LOT_IN) {
            Collection<Long> lot = liste.subList(i, Math.min(i + TAILLE_LOT_IN, liste.size()));
            nb += tagTransfertEtudiantSessionRepository.updateStatutByTagCheckIdIn(lot, statutAttendu, nouveauStatut.get(), now, null);
        }
        if (nb > 0) {
            log.info("{} transfert(s) d'étudiant(s) passé(s) de {} à {}", nb, statutAttendu, nouveauStatutId);
        }
        return nb;

    }
    
    private static boolean isVide(Collection<Long> ids) {
        return ids == null || ids.isEmpty();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void synchroniserStatuts(Collection<Long> tagCheckIdsVides, Collection<Long> tagCheckIdsRenseignes,
            Collection<Long> tagCheckIdsModifies) {
        if (isVide(tagCheckIdsVides) && isVide(tagCheckIdsRenseignes) && isVide(tagCheckIdsModifies)) {
            return;
        }
        
        LocalDateTime now = LocalDateTime.now();

        updateStatutBatch(tagCheckIdsVides, STATUT_A_TRANSFERER, STATUT_ANNULE, now);
        updateStatutBatch(tagCheckIdsVides, STATUT_TRANSFERE, STATUT_TRANSF_AUTRE, now);
        updateStatutBatch(tagCheckIdsRenseignes, STATUT_ANNULE, STATUT_A_TRANSFERER, now);
        updateStatutBatch(tagCheckIdsRenseignes, STATUT_TRANSF_AUTRE, STATUT_A_TRANSFERER, now);
        updateStatutBatch(tagCheckIdsModifies, STATUT_TRANSFERE, STATUT_A_TRANSFERER, now);
    }

    public Map<Long, List<TagTransfertEtudiantSession>> findTransfertsParTagCheck(List<TagCheck> tcs) {
        if (tcs == null || tcs.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = tcs.stream().map(tc -> tc.getId()).collect(Collectors.toList());
        Map<Long, List<TagTransfertEtudiantSession>> result = new HashMap<>();
        for (int i = 0; i < ids.size(); i += TAILLE_LOT_IN) {
            Collection<Long> lot = ids.subList(i, Math.min(i + TAILLE_LOT_IN, ids.size()));
            for (TagTransfertEtudiantSession t : tagTransfertEtudiantSessionRepository.findWithTagTransfertByTagCheckIdIn(lot)) {
                result.computeIfAbsent(t.getTagCheck().getId(), k -> new ArrayList<>()).add(t);
            }
        }
        return result;
    }

    private boolean isTransfere(TagTransfertEtudiantSession ttes) {
        return ttes.getTagTransfertStatut() != null
                && STATUT_TRANSFERE.equals(ttes.getTagTransfertStatut().getId());
    }
}
