package org.esupportail.emargement.services;

import java.io.IOException;
import java.text.ParseException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.stream.Collectors;

import javax.annotation.Resource;
import javax.xml.parsers.ParserConfigurationException;

import org.apache.commons.lang3.time.DateUtils;
import org.apache.commons.lang3.time.StopWatch;
import org.esupportail.emargement.domain.Absence;
import org.esupportail.emargement.domain.AdeBranch;
import org.esupportail.emargement.domain.AdeClassroomBean;
import org.esupportail.emargement.domain.AdeInstructorBean;
import org.esupportail.emargement.domain.AdeResourceBean;
import org.esupportail.emargement.domain.Campus;
import org.esupportail.emargement.domain.Context;
import org.esupportail.emargement.domain.Groupe;
import org.esupportail.emargement.domain.LdapUser;
import org.esupportail.emargement.domain.Location;
import org.esupportail.emargement.domain.Person;
import org.esupportail.emargement.domain.Prefs;
import org.esupportail.emargement.domain.SessionEpreuve;
import org.esupportail.emargement.domain.SessionEpreuve.TypeBadgeage;
import org.esupportail.emargement.domain.SessionLocation;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.domain.TagChecker;
import org.esupportail.emargement.domain.TypeSession;
import org.esupportail.emargement.domain.UserApp;
import org.esupportail.emargement.domain.UserApp.Role;
import org.esupportail.emargement.exceptions.AdeApiRequestException;
import org.esupportail.emargement.repositories.AbsenceRepository;
import org.esupportail.emargement.repositories.AdeBranchRepository;
import org.esupportail.emargement.repositories.ContextRepository;
import org.esupportail.emargement.repositories.GroupeRepository;
import org.esupportail.emargement.repositories.LdapUserRepository;
import org.esupportail.emargement.repositories.LocationRepository;
import org.esupportail.emargement.repositories.PersonRepository;
import org.esupportail.emargement.repositories.PrefsRepository;
import org.esupportail.emargement.repositories.SessionEpreuveRepository;
import org.esupportail.emargement.repositories.SessionLocationRepository;
import org.esupportail.emargement.repositories.TagCheckRepository;
import org.esupportail.emargement.repositories.TagCheckerRepository;
import org.esupportail.emargement.repositories.TypeSessionRepository;
import org.esupportail.emargement.repositories.UserAppRepository;
import org.esupportail.emargement.services.LogService.ACTION;
import org.esupportail.emargement.services.LogService.RETCODE;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.xml.sax.SAXException;

@Service
public class AdeService {
	private final Logger log = LoggerFactory.getLogger(getClass());

	private final static String ADE_STORED_PROJET = "adeStoredProjet";

	public final static String ADE_STORED_COMPOSANTE = "adeStoredComposante";
	
	private static final int ADE_MEMBERS_CHUNK_SIZE = 25;
	
	@Resource
	private AdeApiService adeApiService;

	@Value("${emargement.ade.api.auth_type}")
	private String adeApiAuthType;

	@Autowired
	private PrefsRepository prefsRepository;

	@Autowired
	private LocationRepository locationRepository;
	
	@Autowired	
	private SessionLocationRepository sessionLocationRepository;

	@Autowired
	private AbsenceRepository absenceRepository;
	
	@Autowired
	private AdeBranchRepository adeBranchRepository;
	
	@Autowired
	private TypeSessionRepository typeSessionRepository;
	
	@Autowired
	private ContextRepository contextRepository;
	
	@Autowired
	private TagCheckerRepository tagCheckerRepository;
	
	@Autowired
	private LdapUserRepository ldapUserRepository;
	
	@Autowired
	private TagCheckRepository tagCheckRepository;
	
	@Autowired
	private UserAppRepository userAppRepository;
	
	@Autowired
	private SessionEpreuveRepository sessionEpreuveRepository;
	
	@Autowired
	private PersonRepository personRepository;
	
    @Autowired
    private GroupeRepository groupeRepository;

    @Resource 
    private PreferencesService preferencesService;
    
    @Resource 
    private SessionEpreuveService sessionEpreuveService;

    @Resource    
    private DataEmitterService dataEmitterService;

    @Resource
    private AppliConfigService appliConfigService;
    
	@Resource
	private LogService logService;
	
    @Resource 
    private LdapService ldapService;
    
    @Resource 
    private GroupeService groupeService;

	public List<AdeClassroomBean> getListClassrooms(String sessionId, String idItem, List<Long> selectedIds, Context ctx)  throws  ParseException {
		return adeApiService.getListClassrooms(sessionId, idItem, selectedIds, ctx);
	}
	
	public List<AdeClassroomBean> getListClassrooms2(String sessionId, String idItem, List<Long> selectedIds)  throws  ParseException {
		return adeApiService.getListClassrooms2(sessionId, idItem, selectedIds);
	}

	public Map<String,String> getItemsFromInstructors(String sessionId, String choice) {
		return adeApiService.getItemsFromInstructors(sessionId, choice);
	}
	
	public Map<String, String> getClassroomsList(String sessionId) {
		return adeApiService.getClassroomsList(sessionId);
	}

	public boolean isResourceFolder(String sessionId, String resourceId) throws Exception {
		return adeApiService.isResourceFolder(sessionId, resourceId);
	}

	public Map<Long, String> getResourceLeavesIdNameMap(String sessionId, String resourceId) throws Exception {
		return adeApiService.getResourceLeavesIdNameMap(sessionId, resourceId);
	}

    public Map<String, String> getMapComposantesFormations(String sessionId, String category) {
		return adeApiService.getMapComposantesFormations(sessionId, category);
    }

	public List<AdeResourceBean> getEventsFromXml(String sessionId, String resourceId, String strDateMin, String strDateMax, List<Long> idEvents, String existingSe, boolean update, Context ctx, String libelle) throws IOException, ParseException {
		return adeApiService.getEventsFromXml(sessionId, resourceId, strDateMin, strDateMax, idEvents, existingSe, update, ctx, libelle);
	}
	
	private boolean eventExistsInAde(SessionEpreuve se, String sessionId) throws Exception {
		return adeApiService.eventExistsInAde(se, sessionId);
	}

	private boolean isOldEnoughToDelete(SessionEpreuve se) {
	    return se.getDateCreation().toInstant()
	            .isBefore(Instant.now().minus(24, ChronoUnit.HOURS));
	}

	public Map<String, String> getProjectLists(String sessionId) throws AdeApiRequestException {
		return adeApiService.getProjectLists(sessionId);
	}
	
	public String getConnectionProject(String numProject, String sessionId) throws IOException, ParserConfigurationException, SAXException{
		return adeApiService.getConnectionProject(numProject, sessionId);
	}
	
	protected String getSessionId(boolean forceNewId, String emargementContext, String idProject) throws IOException, ParserConfigurationException, SAXException{
		return adeApiService.getSessionId(forceNewId, emargementContext, idProject);
	}
	
	public void checkEvents(Context context, Date startOfDay) {
		List<SessionEpreuve> ses =
				sessionEpreuveRepository
						.findByContextAndAdeEventIdIsNotNullAndIsAdeOrphanIsNullAndAnneeUnivAndDateCreationLessThan(
								context,
								sessionEpreuveService.getLastAnneeUniv(context.getKey()),
								startOfDay
						);
		if (ses.isEmpty()) {
			log.info("[" + context.getKey() + "] Aucune session à vérifier");
			return;
		}
		List<TagCheck> tcs = tagCheckRepository.findTagCheckBySessionEpreuveIn(ses);
		Set<Long> sessionsAvecAbsOuDate = tcs.stream()
				.filter(tc -> tc.getAbsence() != null || tc.getTagDate() != null)
				.map(tc -> tc.getSessionEpreuve().getId())
				.collect(Collectors.toSet());
		for (SessionEpreuve se : ses) {
			if (sessionsAvecAbsOuDate.contains(se.getId())) {
				se.setAdeOrphan(false);
			}
		}
		List<SessionEpreuve> finalList = ses.stream()
				.filter(se -> !sessionsAvecAbsOuDate.contains(se.getId()))
				.collect(Collectors.toList());
		log.info("[" + context.getKey() + "] Vérification de " + finalList.size() + " sessions");
		if (finalList.isEmpty()) {
			return;
		}
		for (SessionEpreuve se : finalList) {
			log.info("Session à vérifier : " + se.getNomSessionEpreuve()
					+ " [eventId=" + se.getAdeEventId() + "]");
			try {
				if (eventExistsInAde(se, getSessionIdByProjectId(se.getAdeProjectId().toString(), context.getKey()))) {
					log.info("L'évènement ADE de la session epreuve id=" + se.getId()
							+ " existe toujours dans ADE");
				} else {
					log.info("L'évènement ADE de la session epreuve id=" + se.getId()
							+ " n'existe plus dans ADE");
					if (se.getStatutSession() != null &&
							"ENDED".equals(se.getStatutSession().getKey())) {
						sessionEpreuveService.delete(se);
						logService.log(ACTION.DELETE_SESSION_EPREUVE, RETCODE.SUCCESS, "Suppression session epreuve id=" + se.getId() + " car son évènement ADE n'existe plus", null, null, context.getKey(), null);
					} else {
						se.setAdeOrphan(true);
						sessionEpreuveRepository.save(se);
						logService.log(ACTION.UPDATE_SESSION_EPREUVE, RETCODE.SUCCESS, "Session epreuve id=" + se.getId() + " est orpheline car son évènement ADE n'existe plus", null, null, context.getKey(), null);
					}
					log.info("Session epreuve id=" + se.getId()
							+ " est orpheline car son évènement ADE n'existe plus");
				}
			} catch (Exception e) {
				log.error("Erreur lors de la vérification de l'existence de l'évènement ADE de la session epreuve id=" + se.getId(), e);
			}
		}
	}
	
	public String getSessionIdByProjectId(
	 		String projectId,
			String emargementContext
		) throws AdeApiRequestException {
			return getSessionIdByProjectId(projectId, emargementContext, false);
		}

		// On part du principe que l'on mémorise un identifiant de session API ADE
	 	// par projet ADE
		// REM: Eventuellement (ex: API TAPIR de type REST) ce pourra être le même
		//      identifiant de session (ou bearer dans le cas TAPIR) pour tous les
		//      projets
		// REM: emargementContext ne sert vraiment qu'a enregistrer l'id de la 
		//      personne connectée au moment de la récupération de la session. Pas
		//      forcément utile et pas forcément pertinent dans l'interface de
		//      cette méthode. Voir updatePrefs() appelé par la méthode 
		//      getSessionId()
		public String getSessionIdByProjectId(
			String projectId,
			String emargementContext,
			boolean disconnectSessionBeforeNewSessionId
		) throws AdeApiRequestException {
			String sessionId = null;
			try {
				// S'il n'y a pas déjà eu de connexion à l'API dans le cadre d'une
				// interrogation API pour ce projet alors on créé une nouvelle
				//connexion. Sinon, on se contente de récupérer l'id de session
				sessionId = getSessionId(false, emargementContext, projectId);

				// Si la connexion vient d'être créée alors le projet n'est pas
				// encore sélectionné (cas de l'API Web d'ADE)
				// On fait donc un appel API ADE pour sélectioner le projet
				// REM: Dans beaucoup d'autres cas, cet appel sera inutile
				getConnectionProject(projectId, sessionId);

				// Pour vérifier que la session est bien toujours active, on fait
				// un test API en récupérant la liste des projets
				// REM: Il serait préférable de ne pas ajouter ce test la plupart
				// du temps inutile et ne forcer la connexion que si c'est l'appel
				// à l'API (qui suit cette demande d'id de session) qui échoue.
				// Mais c'est sans doute (un peu) plus délicat à mettre en oeuvre.
				if(getProjectLists(sessionId).isEmpty()) {
					// Y a-t-il vraiment des cas, pour lesquels il convient de se
					// déconnecter
					// (voir implémentation de updateSessionEpreuve v1.1.5+)
					if (disconnectSessionBeforeNewSessionId) {
						disconnectSession(emargementContext, projectId);
					}

					// Si la requête a échoué c'est qu'on a récupéré en mémoire un
					// sessionId qui n'est plus valable. On force alors une
					// nouvelle connexion à l'API suivi d'un appel API pour
					// sélectionner le projet (selon le principe de fonction de
					// l'API Web ADE)
					sessionId = getSessionId(true, emargementContext, projectId);
					getConnectionProject(projectId, sessionId);
					log.info("Récupération du projet Ade " + projectId);
				}
			} catch (IOException | ParserConfigurationException | SAXException e) {
				log.error(""+e);
				throw new AdeApiRequestException("ERREUR: Impossible de récupérer un id de session API pour le projet ["
					+ projectId + "]");
			}

			return sessionId;
		}

	@Async
	@Transactional
	public int saveEvents(List<AdeResourceBean> beans, String sessionId, String emargementContext, Campus campus, 
			String idProject, boolean update, String typeSync, List<Long> groupes, Long dureeMax) throws ParseException {
		AdeImportCache.begin("saveEvents:" + emargementContext + ":" + (update ? "update" : "import"));
		try {
		Context ctx = contextRepository.findByContextKey(emargementContext);
		int i = 0;
		String total = String.valueOf(beans.size());
		int maj = 0;
		StopWatch time = new StopWatch( );
		time.start( );
		for(AdeResourceBean ade : beans) {
			boolean isSessionExisted;
			Integer rep = ade.getSessionEpreuve().getAdeRepetition();
			Integer ses = ade.getSessionEpreuve().getAdeSession();
			if (rep != null && ses != null) {
				isSessionExisted = sessionEpreuveRepository.countByAdeActiviteIdAndAdeRepetitionAndAdeSessionAndContext(
						ade.getActivityId(), rep, ses, ctx) > 0;
			} else {
				isSessionExisted = sessionEpreuveRepository
						.countByAdeEventIdAndAdeActiviteIdAndContext(ade.getEventId(), ade.getActivityId(), ctx) > 0;
			}
			if(!isSessionExisted && !update || update){
				SessionEpreuve se = ade.getSessionEpreuve();
				boolean isUpdateOk = false;
				Date today = DateUtils.truncate(new Date(),  Calendar.DATE);
				if(isSessionExisted && update && se.getDateExamen().compareTo(today)>=0) {
					boolean isManualSync = "manual".equals(typeSync);
					if(isManualSync || (ade.getLastImport() != null && ade.getLastUpdate().compareTo(ade.getLastImport())>=0)) {
						clearSessionRelatedData(se);
						isUpdateOk = true;
					}else{
						log.info("Aucune maj de l'évènement car il est déjà à jour , id stocké : " + ade.getEventId());
					}
				}else if(update && se.getDateExamen().compareTo(today)<0) {
					log.info("Aucune maj de l'évènement car l'èvènement est passé , id stocké : " + ade.getEventId());
				}else {
					se.setAdeProjectId(Long.parseLong(idProject));
					se.setDateCreation(new Date());
				}
				boolean isMembersChanged = false;
				if(update) {
					isMembersChanged = adeApiService.haveAnyMemberGroupsBeenUpdated(ade,sessionId, ctx);
				}
				if(update && isMembersChanged && isUpdateOk) {
					List<TagCheck> tcs = tagCheckRepository.findTagCheckBySessionEpreuveId(se.getId());
					tagCheckRepository.deleteAll(tcs);
				}
				if(!isSessionExisted || !update || update && isUpdateOk){
					processSessionEpreuve(se, campus, ctx);
					processTypeSession(ade, se, ctx);
					sessionEpreuveRepository.save(se);
                    long perfT0 = System.currentTimeMillis();
					int nbStudents = processStudents(se, ade, sessionId, groupes, ctx);
                    long perfT1 = System.currentTimeMillis();
					List<SessionLocation> sls = new ArrayList<>();
					processLocations(se, ade, sessionId, ctx, sls, nbStudents);
                    long perfT2 = System.currentTimeMillis();
					//repartition
					sessionEpreuveService.executeRepartition(se.getId(), "alpha");
                    long perfT3 = System.currentTimeMillis();
					processInstructors(ade, sessionId, ctx, sls);
                    long perfT4 = System.currentTimeMillis();

                    log.info("[PERF] session={} students={}ms locations={}ms repartition={}ms instructors={}ms (nbStudents={})",
                            se.getId(),
                            (perfT1 - perfT0),
                            (perfT2 - perfT1),
                            (perfT3 - perfT2),
                            (perfT4 - perfT3),
                            nbStudents);

					if (appliConfigService.isAdeImportAfficherGroupes(ctx)) {
						se.setIsGroupeDisplayed(true);
					}
					i++;
					dataEmitterService.sendDataImport(String.valueOf(i).concat("/").concat(total), emargementContext);
					if(update && isUpdateOk){
						maj++;
					}
					if(dureeMax != null && time.getTime() > dureeMax*1000) {
						log.info("Temps d'import ADE Campus dépassé : " + time.getTime() + "secondes");
						break;
					}
				}
			}
		}
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		String eppn = (auth!=null)?  auth.getName() : "system";
		if(update) {
			log.info("Bilan syncrhonisation ADE : " + maj + " importé(s)");
			logService.log(ACTION.ADE_SYNC, RETCODE.SUCCESS, typeSync + " - Nb maj sessions : " + maj, eppn, null, emargementContext, eppn);
		}
		if(i>0) {
			logService.log(ACTION.ADE_IMPORT, RETCODE.SUCCESS, "Import évènements : " + i, eppn, null, emargementContext, eppn);
		}
		return i;
		} finally {
			AdeImportCache.end();
		}
	}

	private void clearSessionRelatedData(SessionEpreuve se) {
		Long sessionEpreuveId = se.getId();
		List<TagCheck> tcs = tagCheckRepository.findTagCheckBySessionEpreuveId(sessionEpreuveId);
		tagCheckRepository.deleteAll(tcs);
		List<TagChecker> tcers = tagCheckerRepository.findTagCheckerBySessionLocationSessionEpreuveId(sessionEpreuveId);
		tagCheckerRepository.deleteAll(tcers);
		List<SessionLocation> sls =  sessionLocationRepository.findSessionLocationBySessionEpreuveId(sessionEpreuveId);
		sessionLocationRepository.deleteAll(sls);
		se.setDateImport(new Date());
	}
	
	private void processSessionEpreuve(SessionEpreuve se, Campus campus, Context ctx) {
		String libelleAdeBranch = se.getLibelleAdeBranch();
		if(libelleAdeBranch != null) {
			AdeBranch adeBranch = null;
			if(!adeBranchRepository.findByFullPath(libelleAdeBranch).isEmpty()) {
				adeBranch = adeBranchRepository.findByFullPath(libelleAdeBranch).get(0);
			}else {
				adeBranch = new AdeBranch();
				adeBranch.setContext(ctx);
				adeBranch.setFullPath(libelleAdeBranch);
				String splitLibelle[] = libelleAdeBranch.split(">");
				adeBranch.setComposante(splitLibelle[0]);
			}
			adeBranchRepository.save(adeBranch);
			se.setAdeBranch(adeBranch);
		}
		se.setAnneeUniv(String.valueOf(sessionEpreuveService.getCurrentAnneeUnivFromDate(se.getDateExamen())));
		Calendar c = Calendar.getInstance();
	    c.setTime(se.getHeureEpreuve());
	    c.add(Calendar.MINUTE, -15);
	    Date heureConvocation = c.getTime();
	    se.setHeureConvocation(heureConvocation);
		se.setContext(ctx);
		se.setStatutSession(sessionEpreuveService.getStatutSession(se));
		if(se.getTypeBadgeage()==null) {
			se.setTypeBadgeage(TypeBadgeage.SESSION);
		}
		if(campus != null && !campus.equals(se.getCampus())){
			se.setCampus(campus);
		}
		se.setDateImport(new Date());
		sessionEpreuveRepository.save(se);
	}
	
	private void processTypeSession(AdeResourceBean ade, SessionEpreuve se, Context ctx) {
		TypeSession typeSession = null;
		String typeEvent = ade.getTypeEvent();
		if(typeEvent == null) {
			if(!typeSessionRepository.findByKeyAndContext("n/a", ctx).isEmpty()) {
				typeSession = typeSessionRepository.findByKeyAndContext("n/a", ctx).get(0);
			}else {
				typeSession = new TypeSession();
				typeSession.setKey("n/a");
				typeSession.setLibelle("n/a");
				typeSession.setAddByAdmin(true);
				typeSession.setComment("Ajouté d'Ade Campus");
				typeSession.setContext(ctx);
				typeSession.setDateModification(new Date());
				typeSession = typeSessionRepository.save(typeSession);
			}
		}else {
			List<TypeSession> typeSessions = typeSessionRepository.findByKeyAndContext(typeEvent, ctx);
			if(!typeSessions.isEmpty()) {
				typeSession = typeSessions.get(0);
			}else {
				typeSession = new TypeSession();
				typeSession.setKey(ade.getTypeEvent());
				typeSession.setLibelle(ade.getTypeEvent());
				typeSession.setAddByAdmin(true);
				typeSession.setComment("Ajouté d'Ade Campus");
				typeSession.setContext(ctx);
				typeSession.setDateModification(new Date());
				typeSession = typeSessionRepository.save(typeSession);
			}
		}
		se.setTypeSession(typeSession);
	}
	
	private void processStudentInformations(Person person, String stateAde) {
		if (!stateAde.isEmpty()) {
			if (person.getLockSyncAde()) {
				String[] infosState = stateAde.split(";");
				if (infosState.length > 0) {
					if(!infosState[0].isEmpty() && Character.isUpperCase(infosState[0].charAt(0))) {
						person.setFormationType(infosState[0]);
					} else {
						person.setFormationType(null);
					}
				}
				if (infosState.length > 1) {
					boolean isBoursier = infosState[1].toUpperCase().startsWith("O");
					person.setIsBoursier(isBoursier);
				}
				if (infosState.length > 2) {
					boolean isTiers = infosState[2].toUpperCase().startsWith("O");
					person.setHasTierTempory(isTiers);
				}
				if (infosState.length > 3) {
					boolean isRSE = infosState[3].toUpperCase().startsWith("O");
					person.setIsRSE(isRSE);
				}										
				person.setUserModif(null);
			}
		}
		personRepository.save(person);
	}
	private int processStudents(SessionEpreuve se, AdeResourceBean ade, String sessionId, List<Long> groupes, Context ctx) {
		int nbStudents = 0;

        if ("aucune".equals(appliConfigService.getAdeImportSourceParticipants(ctx))) {
            // Pas d'import des participants
            return nbStudents;
        }

        // Reprise de la liste des participants "trainee" telle que déclarée dans ADE
		List<Map<Long, String>> listAdeTrainees = ade.getTrainees();
		// Groupes d'une catégorie hors "trainee" pouvant contenir des membres (paramètre ADE_SUPERGROUPE)
		List<Map<Long, String>> listAdeSuperGroupes = ade.getSuperGroupe();
		boolean hasTrainees = listAdeTrainees != null && !listAdeTrainees.isEmpty();
		boolean hasSuperGroupes = listAdeSuperGroupes != null && !listAdeSuperGroupes.isEmpty();
		if (!hasTrainees) {
			listAdeTrainees = Collections.emptyList();
		}		
        // Il suffit qu'un évènement ADE porte soit une ressource "trainee", soit un "supergroupe"
        // (ADE_SUPERGROUPE) pour que l'on cherche ses membres
        if (hasTrainees || hasSuperGroupes) {
            // Chaque élément de listAdeTrainees représente un groupe d'étudiants
            // Reste a récupérer la liste des étudiants qui composent le groupe
            // Plusieurs options possibles (Cf. configuration du contexte):
            // - Dans ADE les étudiants sont déclarés en tant que membre du groupe (source = ade)
            // - Les étudiants ne sont pas déclarés dans ADE mais il y a un groupe du même nom dans esup-emargement
            //   qui contient la liste des étudiants (source = esup-emargement)
            switch (appliConfigService.getAdeImportSourceParticipants(ctx)) {
                case "ade":
					Set<String> membersSet = new HashSet<>();
					List<String> allMembers1 = new ArrayList<>();
					List<String> allMembers2 = new ArrayList<>();
					List<String> allCodes = new ArrayList<>();
					String adeAttribute = appliConfigService.getAdeMemberAttribute(ctx);
					boolean isAdeCampusLimitQueriesEnabled = appliConfigService.isAdeCampusLimitQueriesEnabled(ctx);
					    if (isAdeCampusLimitQueriesEnabled) {
					    	if (hasTrainees) {
						    	String ids = listAdeTrainees.stream()
						    		    .flatMap(map -> map.keySet().stream())
						    		    .map(Object::toString)
						    		    .collect(Collectors.joining("|"));
						    	allMembers1 = adeApiService.getMembersOfEvent(sessionId, ids, "members", ctx);
					    	}
					    	if(hasSuperGroupes) {
						    	String ids2 = listAdeSuperGroupes.stream()
						    		    .flatMap(map -> map.keySet().stream())
						    		    .map(Object::toString)
						    		    .collect(Collectors.joining("|"));
						        allMembers2 = adeApiService.getMembersOfEvent(sessionId, ids2, "members", ctx);
					    	}
					    } else {
					    	allMembers1 = listAdeTrainees.stream()
					    		    .flatMap(map -> map.keySet().stream())
					    		    .map(key -> adeApiService.getMembersOfEvent(sessionId, key.toString(), "members", ctx))
					    		    .filter(list -> !list.isEmpty())
					    		    .flatMap(List::stream)
					    		    .collect(Collectors.toList());
					    	if(hasSuperGroupes) {
								allMembers2 = listAdeSuperGroupes.stream()
						    		    .flatMap(map -> map.keySet().stream())
						    		    .map(key -> adeApiService.getMembersOfEvent(sessionId, key.toString(), "members", ctx))
						    		    .filter(list -> !list.isEmpty())
						    		    .flatMap(List::stream)
						    		    .collect(Collectors.toList());
					    	}
					    }
					    membersSet.addAll(allMembers1);
					    if(!allMembers2.isEmpty()) {
					    	membersSet.addAll(allMembers2);
					    }
					    List<String> allMembers = new ArrayList<>(membersSet);
						if (!allMembers.isEmpty()) {
							if (isAdeCampusLimitQueriesEnabled) {
								allCodes.addAll(getMembersByChunks(sessionId, allMembers, adeAttribute, ctx));
							} else {
								allCodes = allMembers.stream()
										.map(id -> adeApiService.getMembersOfEvent(sessionId, id, adeAttribute, ctx))
										.filter(list -> !list.isEmpty()).map(list -> list.get(0))
										.collect(Collectors.toList());
							}
						}
		
						String filter = "code".equals(adeAttribute)? "supannEtuId" : "mail";
						List<String> allEppns = allCodes.stream()
							.map(code -> code.split("\\|")[0])
							.collect(Collectors.toList());
						Map<String, LdapUser> users =  ldapService.getLdapUsersFromNumList(allEppns, filter);
						// Préchargement en quelques requêtes (au lieu d'une par étudiant) des personnes déjà connues
						// et des participants déjà inscrits à la session
						Map<String, List<Person>> personsByNum = new HashMap<>();
						Set<Long> personIdsInSession = null;
						if (!allCodes.isEmpty()) {
							Set<String> numsToLoad = new LinkedHashSet<>();
							for (String code : allCodes) {
								String codeEppn = code.split("\\|")[0];
								if ("mail".equals(filter)) {
									LdapUser ldapUserToLoad = users.get(codeEppn);
									if (ldapUserToLoad != null && ldapUserToLoad.getNumEtudiant() != null) {
										numsToLoad.add(ldapUserToLoad.getNumEtudiant());
									}
								} else {
									numsToLoad.add("");
								}
							}
							for (String num : numsToLoad) {
								personsByNum.put(num, new ArrayList<>());
							}
							List<String> numsList = new ArrayList<>(numsToLoad);
							for (int i = 0; i < numsList.size(); i += 500) {
								List<String> numsChunk = numsList.subList(i, Math.min(i + 500, numsList.size()));
								for (Person loaded : personRepository.findByNumIdentifiantInAndContext(numsChunk, ctx)) {
									List<Person> sameNum = personsByNum.get(loaded.getNumIdentifiant());
									if (sameNum != null) {
										sameNum.add(loaded);
									}
								}
							}
							if (se.getId() != null) {
								personIdsInSession = new HashSet<>(tagCheckRepository.findPersonIdsBySessionEpreuveAndContext(se, ctx));
							}
						}
						if(!allCodes.isEmpty()) {
							for (String code : allCodes) {
								String[] dataParts = code.split("\\|");
								String eppn = dataParts[0];
								String numIdentifiant = "";
								String stateAde = dataParts.length > 1 ? dataParts[1] : ""; 
                                if("mail".equals(filter)) {
                                    LdapUser ldapUser = users.get(eppn);
                                    if (ldapUser != null) {
                                        numIdentifiant = ldapUser.getNumEtudiant();
                                    } else {
                                        log.warn("Utilisateur LDAP non trouvé pour le code : " + eppn);
                                        continue; 
                                    }
                                }
								List<Person> persons = personsByNum.get(numIdentifiant);
								if (persons == null) {
									persons = personRepository.findByNumIdentifiantAndContext(numIdentifiant, ctx);
								}
								Person person = null;
								boolean isUnknown = false;
								if(!persons.isEmpty()) {
									person = persons.get(0);
									person.setSyncUpdatedAt(LocalDateTime.now());
									processStudentInformations(person, stateAde);
								}else {
									person = new Person();
									person.setContext(ctx);
									if(!users.isEmpty()) {
										LdapUser ldapUser = users.get(eppn);
										if(ldapUser !=null) {
											person.setEppn(ldapUser.getEppn());
											person.setNumIdentifiant(ldapUser.getNumEtudiant());
											person.setType("student");
											person.setCreatedAt(LocalDateTime.now());
											processStudentInformations(person, stateAde);
											List<Person> sameNumPersons = personsByNum.get(person.getNumIdentifiant());
											if (sameNumPersons != null) {
												sameNumPersons.add(person);
											}
										}else {
											isUnknown= true;
											log.info("code inconnu : " + eppn +  "  --> ne sera pas enregistré");
										}
									}else {
										log.info("Le numéro de cet étudiant à importer d'Ade Campus n'a pas été trouvé dans le ldap : " + eppn);
									}
								}
								if(!isUnknown) {
									boolean alreadyInSession;
									if (personIdsInSession != null && person.getId() != null) {
										alreadyInSession = personIdsInSession.contains(person.getId());
									} else {
										alreadyInSession = tagCheckRepository.findByPersonAndSessionEpreuveAndContext(person, se, ctx) != null;
									}
									if (!alreadyInSession) {
										TagCheck tc = new TagCheck();
										//A voir 
										//tc.setCodeEtape(codeEtape);
										Date endDate =  se.getDateFin() != null? se.getDateFin() : se.getDateExamen();
										List<Absence> absences = absenceRepository.findOverlappingAbsences(person,
			                                    se.getDateExamen(), endDate, se.getHeureEpreuve(), se.getFinEpreuve(), ctx);
										if(!absences.isEmpty()) {
						    				tc.setAbsence(absences.get(0));
						    			}
										tc.setContext(ctx);
										tc.setPerson(person);
										tc.setSessionEpreuve(se);
										tc.setIsTiersTemps(person.getHasTierTempory());
										tagCheckRepository.save(tc);
										if (personIdsInSession != null && person.getId() != null) {
											personIdsInSession.add(person.getId());
										}
										nbStudents++;
									}
									if(groupes!=null && !groupes.isEmpty()) {
										groupeService.addPerson(person, groupes);
									}
								}
							}
						}
                    break;
                case "esup-emargement":
					if (!hasTrainees) {
						log.warn("Mode esup-emargement : l'évènement ADE " + ade.getEventId()
								+ " ne porte aucune ressource trainee (les super-groupes ne sont pas utilisés dans ce mode), aucun participant importé");
					}             	
					// Import des étudiants depuis les groupes esup-emargement portant les
					// même nom que les ressources (hors dossier) ADE
					// Cas d'usage: 1 ressource "trainee" ADE (feuille) = 1 formation
					Set<Person> persons = new HashSet<Person>();
					// listAdeTrainees = liste avec pour chaque ressource une Map contenant une/des entrée(s)
					// (cle "id de la ressource", valeur "name de la ressource") 
					for (Map<Long, String> map : listAdeTrainees) {
						for (Entry<Long, String> entry : map.entrySet()) {
							Long traineeResourceId = entry.getKey();
							Map<Long,String> resourceLeaves;
							try {
								if (isResourceFolder(sessionId, ""+traineeResourceId)) {
									log.debug("La ressource "+traineeResourceId+" est un dossier... Il faut le fouiller");
									// Si la ressource est un dossier
									// alors récupérer toutes les feuilles sous la ressource (toutes profondeurs confondues)
									resourceLeaves = getResourceLeavesIdNameMap(sessionId, ""+traineeResourceId);
								} else {
									log.debug("La ressource "+traineeResourceId+" n'est pas un dossier. On va pouvoir chercher un groupe du même nom dans esup-emargement.");
									resourceLeaves = new HashMap<>();
									resourceLeaves.put(traineeResourceId, entry.getValue());
								}

								for (Entry<Long, String> leafTraineeResource : resourceLeaves.entrySet()) {
									// Recherche par nom du groupe dans esup-emargement
									String expectedGroupName = leafTraineeResource.getValue();
									log.debug("Recherche d'un groupe esup-emargement ayant pour nom ["+expectedGroupName+"]");
									List<Groupe> groupesDuNomGroupeADE = groupeRepository
											.findByNomLikeIgnoreCaseAndContext(expectedGroupName, ctx);
									if (1 == groupesDuNomGroupeADE.size()) {
										Groupe groupe = groupesDuNomGroupeADE.get(0);
										log.info("Un groupe esup-emargement (unique) portant le même nom que la ressource ADE ["
												+ groupe.getNom() + "] a été trouvé.");

										// On récupère toutes les personnes du groupes et on les ajoute
										// à la liste de ceux qui doivent être ajoutés à la session
										// (sans mettre 2 fois le même participant qui serait dans plusieurs groupes)
										Set<Person> groupMembers = groupe.getPersons();
										log.debug("Le groupe ["+expectedGroupName+"] contient "+groupMembers.size()+" membres");
										for (Person groupMember: groupMembers) {
											if (!persons.contains(groupMember)) {
												persons.add(groupMember);
											}
										}
									} else if (0 == groupesDuNomGroupeADE.size()) {
										log.info("Aucun groupe portant le nom [" + expectedGroupName
												+ "] n'a été trouvé dans esup-emargement.");
									} else {
										log.info("Mmmm... Il semblerait qu'il y ait, dans esup-emargement, plusieurs groupes ("
												+ groupesDuNomGroupeADE.size() + ") portant le nom [" + expectedGroupName
												+ "]");
									}
								}
							} catch (Exception e) {
								// Pb avec les appels à ADE ?
								log.error("Erreur lors de la récupération des ressources ADE pour l'import depuis les groupes esup-emargement (ressource " + traineeResourceId + ")", e);
							}
						}
					}

					log.debug("Il y a donc "+persons.size()+" participants à ajouter à la session");
					for (Person person : persons) {
						TagCheck existing = tagCheckRepository.findByPersonAndSessionEpreuveAndContext(person, se, ctx);
						if (existing == null) {
							TagCheck tc = new TagCheck();
							// A voir
							// tc.setCodeEtape(codeEtape);
							tc.setContext(ctx);
							tc.setPerson(person);
							tc.setSessionEpreuve(se);
							// TODO En profiter pour noter dès maintenant les étudiants avec dispense ??
							tagCheckRepository.save(tc);
							nbStudents++;
						}
					}

					break;
                default:
                    log.error("Mode ["+appliConfigService.getAdeImportSourceParticipants(ctx)+"] non supporté");
                    // throw new Exception("Mode ["+appliConfigService.getAdeImportSourceParticipants()+"] non supporté");
                    // FIXME Gestion des erreurs
            } // switch source participants
        } // listAdeTrainees not empty test

		return nbStudents;
	}
	
	// Nombre maximum d'identifiants ADE passés dans une même requête (séparés par '|') quand ADE_LIMIT_QUERIES est actif.
	// Une requête trop volumineuse (detail=13 sur beaucoup de ressources) peut provoquer une erreur HTTP 500 côté ADE.
	

	/**
	 * Récupère les membres (ou un attribut) d'une liste de ressources ADE en regroupant les identifiants par lots.
	 * Si une requête groupée ne retourne rien (erreur ADE type HTTP 500, loguée par getMembersOfEvent),
	 * on se replie sur des requêtes unitaires pour ce lot.
	 */
	private List<String> getMembersByChunks(String sessionId, List<String> ids, String target, Context ctx) {
		Set<String> result = new LinkedHashSet<>();
		for (int i = 0; i < ids.size(); i += ADE_MEMBERS_CHUNK_SIZE) {
			List<String> chunk = ids.subList(i, Math.min(i + ADE_MEMBERS_CHUNK_SIZE, ids.size()));
			List<String> found = adeApiService.getMembersOfEvent(sessionId, String.join("|", chunk), target, ctx);
			if (found.isEmpty() && chunk.size() > 1) {
				log.warn("Requête ADE groupée sans résultat pour " + chunk.size() + " ressources (cible : " + target
					+ "), repli sur des requêtes unitaires");
				for (String id : chunk) {
					result.addAll(adeApiService.getMembersOfEvent(sessionId, id, target, ctx));
				}
			} else {
				result.addAll(found);
			}
		}
		return new ArrayList<>(result);
	}
	
	@Transactional
    public void processLocations(SessionEpreuve se, AdeResourceBean ade, String sessionId, Context ctx,
                                 List<SessionLocation> sls, int nbStudents) throws ParseException {

		List<Map<Long, String>> listAdeClassRooms = ade.getClassrooms();
		boolean isCapaciteSalleEnabled = appliConfigService.isAdeCampusUpdateCapaciteSalleEnabled(ctx);

		if (listAdeClassRooms == null || listAdeClassRooms.isEmpty()) {
			log.warn("Aucune salle ADE trouvée pour la session " + sessionId);
			return;
		}

		// --- Étape 1 : charger toutes les classrooms ADE une fois ---
		Map<Long, List<AdeClassroomBean>> classroomsById = new HashMap<>();
		for (Map<Long, String> map : listAdeClassRooms) {
			for (Entry<Long, String> entry : map.entrySet()) {
				List<AdeClassroomBean> beans = getListClassrooms(sessionId, entry.getKey().toString(), null, ctx);
				if (beans != null && !beans.isEmpty()) {
					classroomsById.put(entry.getKey(), beans);
				}
			}
		}

		if (classroomsById.isEmpty()) {
			log.warn("Aucune classroom ADE valide trouvée pour la session " + sessionId);
			return;
		}

		// --- Étape 2 : calcul du total et de la salle la plus petite ---
		int totalSize = 0;
		int minSize = Integer.MAX_VALUE;
		Long minIdClassroom = null;

		for (Map.Entry<Long, List<AdeClassroomBean>> entry : classroomsById.entrySet()) {
			Long id = entry.getKey();
			List<AdeClassroomBean> beans = entry.getValue();
			int roomMinSize = beans.stream().mapToInt(AdeClassroomBean::getSize).min().orElse(Integer.MAX_VALUE);
			totalSize += beans.stream().mapToInt(AdeClassroomBean::getSize).sum();
			if (roomMinSize < minSize || (roomMinSize == minSize && (minIdClassroom == null || id < minIdClassroom))) {
				minSize = roomMinSize;
				minIdClassroom = id;
			}
		}
		log.info("Session " + sessionId + " - total capacité ADE = " + totalSize + ", min salle ID = " + minIdClassroom);
		
	    List<AdeClassroomBean> selectedBeans = classroomsById.get(minIdClassroom);

		// --- Étape 3 : ajustement si besoin ---
		if (isCapaciteSalleEnabled && nbStudents > totalSize && minIdClassroom != null) {
			int adjustment = nbStudents - totalSize;
			log.info("Ajustement de capacité : +" + adjustment + " sur salle " + minIdClassroom);
			List<Location> locs = locationRepository.findByAdeClassRoomIdAndContext(minIdClassroom, ctx);

	        Location loc;
	        if (!locs.isEmpty()) {
	            loc = locs.get(0);
	            if (locs.size() > 1) {
	                log.warn("Doublons détectés pour la salle " + minIdClassroom + ". Ignorés, première Location utilisée.");
	            }
	            loc.setCapacite(loc.getCapacite() + adjustment);
	            locationRepository.save(loc);
	        }  else {
	            AdeClassroomBean bean = selectedBeans.get(0);
	            loc = new Location();
	            loc.setAdeClassRoomId(bean.getIdClassRoom());
	            loc.setAdresse(bean.getChemin());
	            loc.setCampus(ade.getSessionEpreuve().getCampus());
	            loc.setCapacite(bean.getSize() + adjustment);
	            loc.setContext(ctx);
	            loc.setNom(bean.getNom());
	            locationRepository.save(loc);
			}
			// Mettre à jour le totalSize après ajustement
			totalSize += adjustment;
		}

		// --- Étape 4 : création des SessionLocation ---
	    for (Map.Entry<Long, List<AdeClassroomBean>> entry : classroomsById.entrySet()) {
	        Long adeClassRoomId = entry.getKey();
	        List<AdeClassroomBean> beans = entry.getValue();
	        List<Location> locs = locationRepository.findByAdeClassRoomIdAndContext(adeClassRoomId, ctx);
	        Location location;
	        if (locs.isEmpty()) {
	            AdeClassroomBean bean = beans.get(0);
	            location = new Location();
	            location.setAdeClassRoomId(adeClassRoomId);
	            location.setAdresse(bean.getChemin());
	            location.setCampus(ade.getSessionEpreuve().getCampus());
	            location.setCapacite(bean.getSize());
	            location.setContext(ctx);
	            location.setNom(bean.getNom());
	            locationRepository.save(location);
	        } else {
	            location = locs.get(0);
	            if (locs.size() > 1) {
	                log.warn("Doublons détectés pour adeClassRoomId=" + adeClassRoomId +
	                        ". Ignorés, première Location utilisée.");
	            }
	        }
	        
	        SessionLocation existingSl = sessionLocationRepository.findBySessionEpreuveAndLocationAndContext(se, location, ctx);

			if (existingSl == null) {
				SessionLocation sl = new SessionLocation();
				sl.setCapacite(location.getCapacite());
				sl.setContext(ctx);
				sl.setLocation(location);
				sl.setSessionEpreuve(se);
				sl.setPriorite(1);
				sls.add(sessionLocationRepository.save(sl));
			} else {
				existingSl.setCapacite(location.getCapacite());
				sls.add(sessionLocationRepository.save(existingSl));
			}
	    }
	    log.info("processLocations terminé pour session " + sessionId);
	}
	
	private void processInstructors(AdeResourceBean ade, String sessionId, Context ctx, List<SessionLocation> sls) {
		List<Map<Long, String>> listAdeInstructors = ade.getInstructors();
		if(listAdeInstructors!= null &&!listAdeInstructors.isEmpty()) {
			String firstId = listAdeInstructors.get(0).keySet().toArray()[0].toString();
			String fatherIdInstructor = adeApiService.getFatherIdResource(sessionId, firstId, "instructor", "true");
			for(Map<Long, String> map : listAdeInstructors) {
				for (Entry<Long, String> entry : map.entrySet()) {
					List<AdeInstructorBean> adeInstructorBeans = adeApiService.getListInstructors(sessionId, fatherIdInstructor, entry.getKey().toString());
					for(AdeInstructorBean bean : adeInstructorBeans) {
						UserApp userApp = null;
						List<LdapUser> ldapUsers = ldapUserRepository.findByEmailContainingIgnoreCase(bean.getEmail());
						if (bean.getEmail() == null || bean.getEmail().isEmpty()) {
							log.warn("Import surveillant impossible car l'email est vide pour le surveillant : "
									+ bean.getNom());
						}
						if(!ldapUsers.isEmpty()) {
							String eppn = ldapUsers.get(0).getEppn();
							userApp = userAppRepository.findByEppnAndContext(eppn, ctx);
							if(userApp == null) {
								userApp = new UserApp();
								userApp.setContext(ctx);
								userApp.setDateCreation(new Date());
								String splitInst[] = bean.getPath().split("\\.");
								if(splitInst.length > 1) {
									userApp.setSpeciality(splitInst[1]);
								}
								userApp.setContextPriority(0);
								userApp.setEppn(ldapUsers.get(0).getEppn());
								Role role = appliConfigService.isAdeCampusInstructorManager(ctx)? Role.MANAGER : Role.SUPERVISOR;
								userApp.setUserRole(role);
							}
							userAppRepository.save(userApp);
						}
						//On associe à un surveillant
						if(!sls.isEmpty()) {
							for(SessionLocation sl : sls) {
								if(userApp != null) {
									TagChecker existing = tagCheckerRepository.findByUserAppAndSessionLocation(userApp, sl);
									if (existing == null) {
										TagChecker tc =  new TagChecker();
										tc.setContext(ctx);
										tc.setUserApp(userApp);
										tc.setSessionLocation(sl);
										tagCheckerRepository.save(tc);
									}
								}else {
									log.warn("Import surveillant impossible car la personne correspondant à cet email :" + bean.getEmail() + 
											", n'est pas dans le ldap "  );
								}
							}
						}
					}
				}
			}
		}
	}
	
	public List<AdeResourceBean> getAdeBeans(String sessionId, String strDateMin, String strDateMax, List<Long> idEvents, String existingSe, 
			String codeComposante, List<String> idList, Context ctx, boolean update, String libelle) throws IOException, ParserConfigurationException, SAXException, ParseException{
        List<AdeResourceBean> adeResourceBeans = new ArrayList<>();

		if("myEvents".equals(codeComposante)) {
	        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
			List<LdapUser> ldapUsers = ldapService.getUsers(auth.getName());
			if(!ldapUsers.isEmpty()) {
				String supannEmpId = ldapUsers.get(0).getNumPersonnel();
				String fatherId = adeApiService.getIdComposante(sessionId, supannEmpId, "instructor", true);
				adeResourceBeans = adeApiService.getEventsFromXml(sessionId, fatherId, strDateMin, strDateMax, idEvents, existingSe, update, ctx, libelle);
			}	
		} else if (idList != null && !idList.isEmpty()) {
			for (String id : idList) {
				List<AdeResourceBean> beansTrainee = getEventsFromXml(sessionId, id, strDateMin, strDateMax, idEvents,
						existingSe, update, ctx, libelle);
				adeResourceBeans.addAll(beansTrainee);
			}
		} else {
			List<AdeResourceBean> beansTrainee = getEventsFromXml(sessionId, null, strDateMin, strDateMax, idEvents,
					existingSe, update, ctx, libelle);
			adeResourceBeans.addAll(beansTrainee);
		}
        return adeResourceBeans; 
    }
	
	public void disconnectSession(String emargementContext, String idProject) {
		adeApiService.disconnectSession(emargementContext, idProject);
	}

	public void updateSessionEpreuve(List<SessionEpreuve> seList, String emargementContext, String typeSync, Context ctx) throws AdeApiRequestException, IOException, ParseException {
		AdeImportCache.begin("updateSessionEpreuve:" + emargementContext + ":" + typeSync);
		try {
		for (SessionEpreuve se : seList) {
			boolean isSessionExisted;
			if (se.getAdeRepetition() != null && se.getAdeSession() != null) {
				isSessionExisted = sessionEpreuveRepository.countByAdeActiviteIdAndAdeRepetitionAndAdeSessionAndContext(
						se.getAdeActiviteId(), se.getAdeRepetition(), se.getAdeSession(), ctx) > 0;
			} else {
				isSessionExisted = sessionEpreuveRepository.countByAdeEventIdAndAdeActiviteIdAndContext(
						se.getAdeEventId(), se.getAdeActiviteId(), ctx) > 0;
			}
			if (!isSessionExisted) {
			    se.setAdeOrphan(true);
			    // adeRepetition et adeSession sont intentionnellement conservés :
			    // le triplet reste utile pour audit/debug.
			    // L'exclusion des orphelines dans findExistingSessionForEvent
			    // (via isAdeOrphanFalse) empêche tout faux match futur.
			    sessionEpreuveRepository.save(se);
			}
			if(!isSessionExisted) {
	          se.setAdeOrphan(true);
	          sessionEpreuveRepository.save(se);
	          log.info("La session epreuve id="+se.getId()+" est orpheline car son évènement ADE n'existe plus dans l'API");
			}else {
				 String idProject = String.valueOf(se.getAdeProjectId());
				 String sessionId = getSessionIdByProjectId(idProject, emargementContext, false);
				 List<Long> idEvents  = Arrays.asList(se.getAdeEventId());
				 List<AdeResourceBean> beans = getEventsFromXml(sessionId , null, null, null, idEvents, "", true, ctx, null);
					if(!beans.isEmpty()) {
						saveEvents(beans, sessionId, emargementContext, null, idProject, true, typeSync, null, null);
					}
			}
		}
		} finally {
			AdeImportCache.end();
		}
	}
	
    public String getJsonfile(String fatherId, String emargementContext, String category, String idProject) {
		return adeApiService.getJsonfile(fatherId, emargementContext, category, idProject);
	}

	public int importEvents(List<Long> idEvents, String emargementContext, String strDateMin, String strDateMax,
			String newGroupe, List<Long> existingGroupe, String existingSe, String codeComposante,
			Campus campus, List<String> idList, List<AdeResourceBean> beans, String idProject, Long dureeMax, boolean update, String libelle)
			throws AdeApiRequestException, IOException, ParserConfigurationException, SAXException, ParseException{
		AdeImportCache.begin("importEvents:" + emargementContext + ":" + (update ? "update" : "import"));
		try {
		int nbImports = 0;
		if (idEvents != null) {
			Authentication auth = SecurityContextHolder.getContext().getAuthentication();
			if(idProject == null) {
				idProject = getCurrentProject(null, auth.getName(), emargementContext);
			}
			String sessionId = getSessionIdByProjectId(idProject, emargementContext);
			Context ctx = contextRepository.findByKey(emargementContext);
			if(beans == null) {
				beans = getAdeBeans(sessionId, strDateMin, strDateMax, idEvents, existingSe,
						codeComposante, idList, ctx, update, libelle);
			}
			if (!beans.isEmpty()) {
				List<Long> groupes = new ArrayList<>();
				if (appliConfigService.isAdeCampusGroupeAutoEnabled(ctx)) {
					if (existingGroupe != null) {
						groupes.addAll(existingGroupe);
					}
					if (newGroupe!=null && !newGroupe.isEmpty() && auth != null) {
						Groupe groupe = groupeService.createNewGroupe(newGroupe, emargementContext,
								sessionEpreuveService.getCurrentanneUniv(), auth.getName());
						groupes.add(groupe.getId());
					}
				}
				dataEmitterService.sendDataImport("0/".concat(String.valueOf(beans.size())), emargementContext);
				nbImports = saveEvents(beans, sessionId, emargementContext, campus, idProject, update, null, groupes, dureeMax);
			} else {
				log.info("Aucun évènement à importer");
			}
		}
		return nbImports;
		} finally {
			AdeImportCache.end();
		}
	}
	
	public List<String> getValuesPref(String eppn, String pref) {
	    List<String> values = new ArrayList<>(); 
	    List<Prefs> prefsAdeStored = prefsRepository.findByUserAppEppnAndNom(eppn, pref);
	    if (!prefsAdeStored.isEmpty()) {
	        List<String> temp = prefsAdeStored.stream()
	                .map(Prefs::getValue)
	                .collect(Collectors.toList());
	        if (!temp.isEmpty() && temp.get(0) != null) { // Check if temp has elements and is non-null
	            String[] splitAll = temp.get(0).split(";;");
	            values = Arrays.asList(splitAll);
	            Collections.sort(values);
	        } else if (!temp.isEmpty()) {
	            prefsRepository.delete(prefsAdeStored.get(0));
	        }
	    }
	    return values;
	}
	
	public List<String> getPrefByContext(String nom) {
		List<String> values = new ArrayList<>();
		List<Prefs> prefs = prefsRepository.findByNom(nom);
		if(!prefs.isEmpty()) {
			String liste =  prefs.get(0).getValue().trim();
			String [] splitList = liste.split(",");
			values = Arrays.asList(splitList);
		}
		return values;
	}
	
	public List<String> getPrefByContext(String nom, Context ctx) {
		List<String> values = new ArrayList<>();
		List<Prefs> prefs = prefsRepository.findByNomAndContext(nom, ctx);
		if(!prefs.isEmpty()) {
			String liste =  prefs.get(0).getValue().trim();
			String [] splitList = liste.split(",");
			values = Arrays.asList(splitList);
		}

		return values;
	}
	
	public String getCurrentProject(String projet, String eppn, String emargementContext) {
	    if (!appliConfigService.getProjetAde(emargementContext).isEmpty()) {
	        return appliConfigService.getProjetAde(emargementContext);
	    }
	    if (projet != null && !projet.isEmpty()) {
	        preferencesService.updatePrefs(ADE_STORED_PROJET, projet, eppn, emargementContext, "dummy");
	        return projet;
	    }
	    return getValuesPref(eppn, ADE_STORED_PROJET).isEmpty() ? "0" : getValuesPref(eppn, ADE_STORED_PROJET).get(0);
	}
}