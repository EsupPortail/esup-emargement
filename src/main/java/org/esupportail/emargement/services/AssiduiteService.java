package org.esupportail.emargement.services;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.annotation.Resource;

import org.esupportail.emargement.repositories.TagTransfertRepository;
import org.esupportail.emargement.domain.Absence;
import org.esupportail.emargement.domain.AssiduiteBean2;
import org.esupportail.emargement.domain.Person;
import org.esupportail.emargement.domain.Context;
import org.esupportail.emargement.domain.EsupSignature;
import org.esupportail.emargement.domain.SessionEpreuve;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.domain.TagChecker;
import org.esupportail.emargement.domain.TagTransfertEtudiantSession;
import org.esupportail.emargement.domain.dto.ResultatAssiduiteDTO;
import org.esupportail.emargement.repositories.EsupSignatureRepository;
import org.esupportail.emargement.repositories.GroupeRepository;
import org.esupportail.emargement.repositories.MotifAbsenceRepository;
import org.esupportail.emargement.repositories.SessionEpreuveRepository;
import org.esupportail.emargement.repositories.TagCheckRepository;
import org.esupportail.emargement.repositories.TagCheckerRepository;
import org.esupportail.emargement.repositories.TagTransfertStatutRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

@Service
public class AssiduiteService {
	
    @Autowired
	TagCheckerRepository tagCheckerRepository;
	
	@Autowired
	TagCheckRepository tagCheckRepository;
	
	@Autowired
	GroupeRepository groupeRepository;
	
	@Autowired
	EsupSignatureRepository esupSignatureRepository;
	
	@Autowired
	SessionEpreuveRepository sessionEpreuveRepository;
	
	@Autowired
	MotifAbsenceRepository motifAbsenceRepository;

	@Autowired
	TagTransfertRepository tagTransfertRepository;

	@Autowired
	TagTransfertStatutRepository tagTransfertStatutRepository;
	
	@Resource
	TagCheckService tagCheckService;
	
	@Resource
    SessionEpreuveService sessionEpreuveService;
	
	@Resource
	ContextService contextService;
	
	@Resource
	TagCheckerService tagCheckerService;
	
	@Resource
	AppliConfigService appliConfigService;

	@Resource
	PersonService personService;


	
	// ----------------------------------------------------------------
	// Utilitaire date
	// ----------------------------------------------------------------

	public Date toDate(LocalDate ld) {
	    return Date.from(ld.atStartOfDay(ZoneId.systemDefault()).toInstant());
	}

	// ----------------------------------------------------------------
	// Branche surveillants
	// ----------------------------------------------------------------

	public void populateModelForSurveillants(Model model, AssiduiteBean2 bean, Date debut, Date fin) {
		String situation = bean.getSituation();
		List<TagChecker> tcers;
		if ("nonEmarg".equalsIgnoreCase(situation)) {
			tcers = tagCheckerRepository.findByTagDateIsNullAndSessionLocationSessionEpreuveDateExamenBetween(debut,
					fin);
		} else if ("presence".equalsIgnoreCase(situation)) {
			tcers = tagCheckerRepository.findByTagDateIsNotNullAndSessionLocationSessionEpreuveDateExamenBetween(debut,
					fin);
		} else {
			tcers = tagCheckerRepository.findBySessionLocationSessionEpreuveDateExamenBetween(debut, fin);
		}

		List<TagChecker> result = tcers
				.stream().collect(Collectors.toMap(t -> t.getSessionLocation().getSessionEpreuve().getId(),
						Function.identity(), (a, b) -> a, LinkedHashMap::new))
				.values().stream().collect(Collectors.toList());

		tagCheckerService.setNomPrenom4TagCheckers(result);
		model.addAttribute("tagCheckers", result);
	}

	// ----------------------------------------------------------------
	// Branche étudiants
	// ----------------------------------------------------------------

	public ResultatAssiduiteDTO populateTagChecksForEtudiants(Model model,
	                                                      AssiduiteBean2 bean,
	                                                      Date debut, Date fin) {
	    if (bean.getSituation() == null) {
	        bean.setSituation("absence");
	    }

	    List<TagCheck> tcs = loadTagChecks(bean, debut, fin);
	    model.addAttribute("formationTypes", personService.getRegimeChoices(contextService.getcurrentContext().getKey(), contextService.getcurrentContext()));

	    if (!"absence".equalsIgnoreCase(bean.getSituation())) {
	        populateEsupSignatureMap(model, tcs);
	    }

	    tcs = applyFilters(tcs, bean);

		boolean transfertConfigEnabled = appliConfigService.isTransfertEnabled(contextService.getcurrentContext().getKey());
		boolean isTransfertEnabled = !"presence".equalsIgnoreCase(bean.getSituation()) && transfertConfigEnabled;
	    if (transfertConfigEnabled) {
			// Fait hors du premier filtre pour éviter de charger les transferts avant de filtrer les tags
	        tcs = applyTransfertFilters(tcs, bean);
	    }
	    

	    tagCheckService.setNomPrenomTagChecks(tcs, true, true, true);
	    return new ResultatAssiduiteDTO(tcs, isTransfertEnabled);
	}

	private List<TagCheck> loadTagChecks(AssiduiteBean2 bean, Date debut, Date fin) {
	    if ("absence".equalsIgnoreCase(bean.getSituation())) {
	        return tagCheckRepository
	            .findByTagDateIsNullAndAbsenceMotifAbsenceIdIsNotNullAndSessionEpreuveDateExamenBetweenOrTagDateIsNullAndSessionEpreuveDateFinBetweenOrTagDateIsNullAndSessionEpreuveDateExamenLessThanEqualAndSessionEpreuveDateFinGreaterThanEqual(
	                debut, fin, debut, fin, debut, fin);
	    } else if ("presence".equalsIgnoreCase(bean.getSituation())) {
	        return tagCheckRepository
	            .findByTagDateIsNotNullAndSessionEpreuveDateExamenBetweenOrTagDateIsNotNullAndSessionEpreuveDateFinBetweenOrTagDateIsNotNullAndSessionEpreuveDateExamenLessThanEqualAndSessionEpreuveDateFinGreaterThanEqual(
	                debut, fin, debut, fin, debut, fin);
	    }
		else if ("all".equalsIgnoreCase(bean.getSituation())) {
	        return tagCheckRepository
	            .findBySessionEpreuveDateExamenBetweenOrSessionEpreuveDateFinBetweenOrSessionEpreuveDateExamenLessThanEqualAndSessionEpreuveDateFinGreaterThanEqual(
	                debut, fin, debut, fin, debut, fin);
	    }
		else {
			 return tagCheckRepository
	           .findByTagDateIsNullAndAbsenceMotifAbsenceIdIsNullAndSessionEpreuveDateExamenBetweenOrTagDateIsNullAndSessionEpreuveDateFinBetweenOrTagDateIsNullAndSessionEpreuveDateExamenLessThanEqualAndSessionEpreuveDateFinGreaterThanEqual(
	                debut, fin, debut, fin, debut, fin);
		}
	}

	private void populateEsupSignatureMap(Model model, List<TagCheck> tcs) {
	    List<EsupSignature> signList = esupSignatureRepository.findByTagCheckIn(tcs);
	    Map<Long, EsupSignature> mapTc = new HashMap<>();
	    for (EsupSignature sign : signList) {
	        if (sign.getTagCheck() != null) {
	            mapTc.put(sign.getTagCheck().getId(), sign);
	        }
	    }
	    model.addAttribute("mapTc", mapTc);
	}

	// ----------------------------------------------------------------
	// Filtres en pipeline
	// ----------------------------------------------------------------

	private List<TagCheck> applyFilters(List<TagCheck> tcs, AssiduiteBean2 bean) {
	    Stream<TagCheck> stream = tcs.stream();

	    if (bean.getMotifType() != null && !bean.getMotifType().isEmpty()) {
	        String motifType = bean.getMotifType();
	        stream = stream.filter(tc ->
	            tc.getAbsence() != null
	            && tc.getAbsence().getMotifAbsence() != null
	            && tc.getAbsence().getMotifAbsence().getTypeAbsence().name()
	                  .equalsIgnoreCase(motifType));
	    }

	    // CORRECTIF BUG : était getMotifType() != null dans le code original
	    if (bean.getMotifStatut() != null && !bean.getMotifStatut().isEmpty()) {
	        String motifStatut = bean.getMotifStatut();
	        stream = stream.filter(tc ->
	            tc.getAbsence() != null
	            && tc.getAbsence().getMotifAbsence() != null
	            && tc.getAbsence().getMotifAbsence().getStatutAbsence().name()
	                  .equalsIgnoreCase(motifStatut));
	    }

	    if (bean.getMotifAbsenceId() != null) {
	        Long id = bean.getMotifAbsenceId();
	        stream = stream.filter(tc ->
	            tc.getAbsence() != null
	            && tc.getAbsence().getMotifAbsence() != null
	            && Objects.equals(tc.getAbsence().getMotifAbsence().getId(), id));
	    }

	    if (bean.getSearchValue() != null && !bean.getSearchValue().isEmpty()) {
	        String eppn = bean.getSearchValue();
	        stream = stream.filter(tc ->
	            tc.getPerson() != null
	            && Objects.equals(tc.getPerson().getEppn(), eppn));
	    }

	    if (bean.getGroupe() != null) {
	        stream = stream.filter(tc ->
	            tc.getPerson() != null
	            && tc.getPerson().getGroupes().contains(bean.getGroupe()));
	    }

	    if (bean.getSessionEpreuve() != null) {
	        stream = stream.filter(tc ->
	            Objects.equals(tc.getSessionEpreuve(), bean.getSessionEpreuve()));
	    }

		if (bean.getAdeVET() != null && !bean.getAdeVET().isEmpty()) {
            stream = stream.filter(tc ->
                tc.getSessionEpreuve() != null
                && Objects.equals(
                    tc.getSessionEpreuve().getAdeVET(), bean.getAdeVET()));
        }

	    if (bean.getIdAdeBranch() != null) {
	        Long idBranch = bean.getIdAdeBranch();
	        stream = stream.filter(tc ->
	            tc.getSessionEpreuve() != null
	            && tc.getSessionEpreuve().getAdeBranch() != null
	            && Objects.equals(
	                tc.getSessionEpreuve().getAdeBranch().getId(), idBranch));
	    }

		if (bean.getTagTransfertId() != null) {
            Long idTagTransfert = bean.getTagTransfertId();
            stream = stream.filter(tc ->
                tc.getTagTransfertEtudiantSessions() != null 
                && tc.getTagTransfertEtudiantSessions().stream().anyMatch(t -> t.getTagTransfert() != null && Objects.equals(t.getTagTransfert().getId(), idTagTransfert))
            );
        }

      if (bean.getTagTransfertStatutId() != null && !bean.getTagTransfertStatutId().isEmpty()) {
			String idTagTransfertStatut = bean.getTagTransfertStatutId();
			
			stream = stream.filter(tc ->
				 tc.getTagTransfertEtudiantSessions() != null 
				 && tc.getTagTransfertEtudiantSessions().stream().anyMatch(t -> 
					  t.getTagTransfertStatut() != null 
					  && Objects.equals(String.valueOf(t.getTagTransfertStatut().getId()), idTagTransfertStatut)
				 )
			);
	  	}

	    if (bean.getFormationType() != null && !bean.getFormationType().isEmpty()) {
	        String regime = bean.getFormationType();
	        stream = stream.filter(tc -> {
	            Person person = tc.getPerson();
	            return person != null && regime.equals(person.getFormationType());
	        });
	    }

	    if (bean.isBoursier()) {
	        stream = stream.filter(tc -> tc.getPerson() != null && tc.getPerson().getIsBoursier());
	    }

	    if (bean.isRse()) {
	        stream = stream.filter(tc -> tc.getPerson() != null && tc.getPerson().getIsRSE());
	    }

	    if (bean.isTiersTemps()) {
	        stream = stream.filter(tc -> tc.getPerson() != null && tc.getPerson().getHasTierTempory());
	    }

	    if (bean.isFormaSup()) {
	        stream = stream.filter(tc -> tc.getPerson() != null && tc.getPerson().getFormasupLinked());
	    }

	    return stream.collect(Collectors.toList());
	}

	private List<TagCheck> applyTransfertFilters(List<TagCheck> tcs, AssiduiteBean2 bean) {
	    Long idTagTransfert = bean.getTagTransfertId();
	    String idTagTransfertStatut = bean.getTagTransfertStatutId() != null && !bean.getTagTransfertStatutId().isEmpty()
	        ? bean.getTagTransfertStatutId() : null;

	    if (idTagTransfert == null && idTagTransfertStatut == null) {
	        return tcs;
	    }

	    return tcs.stream()
        .filter(tc -> tc.getTagTransfertEtudiantSessions() != null && 
                      tc.getTagTransfertEtudiantSessions().stream().anyMatch(t -> 
            (idTagTransfert == null 
                || (t.getTagTransfert() != null && Objects.equals(t.getTagTransfert().getId(), idTagTransfert)))
            && (idTagTransfertStatut == null 
                || (t.getTagTransfertStatut() != null && Objects.equals(t.getTagTransfertStatut().getId(), idTagTransfertStatut)))
        ))
        .collect(Collectors.toList());
	}

	// ----------------------------------------------------------------
	// Modèle commun
	// ----------------------------------------------------------------

	public void populateCommonModel(Model model,
	                                  AssiduiteBean2 bean,
	                                  List<TagCheck> tcs,
	                                  Date debut, Date fin,
	                                  String resolvedRange) {

		List<SessionEpreuve> sessions = sessionEpreuveRepository.getAllSessionEpreuveForAssiduiteByContext(debut, fin, contextService.getcurrentContext().getId());
		boolean isAdeVETActive = appliConfigService.isAdeVetDisplayed(contextService.getcurrentContext());
		List<String> uniqueAdeVETs = new ArrayList<>();
		if (isAdeVETActive && tcs != null) {
			uniqueAdeVETs = tcs.stream()
				.map(TagCheck::getSessionEpreuve)
				.filter(se -> se != null)
				.map(SessionEpreuve::getAdeVET)
				.filter(vet -> vet != null && !vet.isEmpty())
				.distinct()
				.collect(Collectors.toList());
		}
		Context context = contextService.getcurrentContext();
	    model.addAttribute("datesRangeSelect",      resolvedRange);
	    model.addAttribute("isTagCheckerDisplayed", appliConfigService.isTagCheckerDisplayed());
	    model.addAttribute("absencesPage",          tcs);
	    model.addAttribute("tcs",                   tcs);
	    model.addAttribute("mapTcs",                tagCheckService.getPersonWithTotalDuration(tcs));
	    model.addAttribute("mapDays",               tagCheckService.getPersonWithTotalDays(tcs));
	    model.addAttribute("mapSessions",           tagCheckService.getPersonWithTotalSessionCount(tcs));
	    model.addAttribute("nbSessionsDistinctes",  tagCheckService.getNbSessionsDistinctes(tcs));
	    model.addAttribute("nbEtudiantsDistincts",  tagCheckService.getNbEtudiantsDistincts(tcs));
	    model.addAttribute("assiduiteBean",         bean);
	    model.addAttribute("groupes",               groupeRepository.findAllByOrderByNom());
		model.addAttribute("sessions",           sessions);
		model.addAttribute("tagTransferts",      tagTransfertRepository.findAllByContext(context));
		model.addAttribute("tagTransfertStatuts", tagTransfertStatutRepository.findAll());
		model.addAttribute("uniqueAdeVETs",      uniqueAdeVETs);
	    model.addAttribute("motifAbsences",         motifAbsenceRepository.findByIsActifTrueOrderByLibelle());
	    model.addAttribute("absence",               new Absence());
	   model.addAttribute("adeBranches",           sessionEpreuveService.getAdeBranches());
		model.addAttribute("formationTypes", personService.getRegimeChoices(contextService.getcurrentContext().getKey(), contextService.getcurrentContext()));
	}

}
