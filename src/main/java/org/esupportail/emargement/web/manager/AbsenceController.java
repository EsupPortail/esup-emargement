package org.esupportail.emargement.web.manager;

import java.io.IOException;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.annotation.Resource;
import javax.validation.Valid;

import org.esupportail.emargement.annotations.HelpPage;
import org.esupportail.emargement.domain.Absence;
import org.esupportail.emargement.domain.Absence.OrigineAbsence;
import org.esupportail.emargement.domain.Absence.StatutValidation;
import org.esupportail.emargement.domain.LdapUser;
import org.esupportail.emargement.domain.MotifAbsence.StatutAbsence;
import org.esupportail.emargement.domain.MotifAbsence.TypeAbsence;
import org.esupportail.emargement.domain.Person;
import org.esupportail.emargement.domain.StoredFile;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.repositories.AbsenceRepository;
import org.esupportail.emargement.repositories.LdapUserRepository;
import org.esupportail.emargement.repositories.MotifAbsenceRepository;
import org.esupportail.emargement.repositories.PersonRepository;
import org.esupportail.emargement.repositories.StoredFileRepository;
import org.esupportail.emargement.repositories.TagCheckRepository;
import org.esupportail.emargement.repositories.UserAppRepository;
import org.esupportail.emargement.services.AbsenceEtudiantService;
import org.esupportail.emargement.services.AbsenceService;
import org.esupportail.emargement.services.ContextService;
import org.esupportail.emargement.services.LdapService;
import org.esupportail.emargement.services.LogService;
import org.esupportail.emargement.services.LogService.ACTION;
import org.esupportail.emargement.services.LogService.RETCODE;
import org.esupportail.emargement.services.PersonService;
import org.esupportail.emargement.services.StoredFileService;
import org.esupportail.emargement.services.TagCheckService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/{emargementContext}")
@PreAuthorize(value="@userAppService.isAdmin() or @userAppService.isManager()")
@HelpPage("absence")
public class AbsenceController {
	
	@Autowired
	MotifAbsenceRepository motifAbsenceRepository;
	
	@Autowired
	StoredFileRepository storedFileRepository;
	
	@Autowired
	AbsenceRepository absenceRepository;
	
	@Autowired
	UserAppRepository userAppRepository;
	
	@Autowired
	LdapUserRepository ldapUserRepository;
	
	@Autowired
	TagCheckRepository tagCheckRepository;
	
	@Autowired
	PersonRepository personRepository;
	
	@Resource
	ContextService contexteService;
	
	@Resource
	LogService logService;
	
	@Resource
	StoredFileService storedFileService;
	
	@Resource
	LdapService ldapService;
	
	@Resource
	PersonService personService;
	
	@Resource
	TagCheckService tagCheckService;
	
	@Resource
	AbsenceService absenceService;

	@Autowired
	AbsenceEtudiantService absenceEtudiantService;

	private final Logger log = LoggerFactory.getLogger(getClass());
    
	@ModelAttribute("active")
	public static String getActiveMenu() {
		return "absence";
	}
	
	@GetMapping(value = "/manager/absence")
	public String list(Model uiModel) {
		List<Absence> absences = absenceRepository.findByStatutValidation(StatutValidation.VALIDEE);
		List<Person> persons = absences.stream().map(abs -> abs.getPerson())
				.collect(Collectors.toList());
		personService.setNomPrenom(persons);
		for (Absence abs : absences) {
			abs.setNbStoredFiles(storedFileRepository.countByAbsence(abs));
		}
		uiModel.addAttribute("absences", absences);
		return "manager/absence/list";
	}

	@GetMapping(value = "/manager/absence/declarations")
	public String declarations(@RequestParam(required = false, defaultValue = "EN_ATTENTE") String statut, Model uiModel) {
		StatutValidation statutValidation = StatutValidation.EN_ATTENTE;
		if(StatutValidation.REFUSEE.name().equals(statut)) {
			statutValidation = StatutValidation.REFUSEE;
		} else if(StatutValidation.VALIDEE.name().equals(statut)) {
			statutValidation = StatutValidation.VALIDEE;
		}
		List<Absence> absences = absenceEtudiantService.getDeclarations(contexteService.getcurrentContext(), statutValidation);
		personService.setNomPrenom(absences.stream().map(abs -> abs.getPerson()).collect(Collectors.toList()));
		Map<Long, List<Absence>> remplacees = new HashMap<>();
		for (Absence abs : absences) {
			abs.setNbStoredFiles(storedFileRepository.countByAbsence(abs));
			if(!StatutValidation.VALIDEE.equals(statutValidation)) {
				remplacees.put(abs.getId(), absenceEtudiantService.getAbsencesRemplacees(abs));
			}
		}
		uiModel.addAttribute("remplacees", remplacees);
		uiModel.addAttribute("active", "absenceEtudiant");
		uiModel.addAttribute("statut", statutValidation.name());
		uiModel.addAttribute("absences", absences);
		return "manager/absence/declarations";
	}

	@Transactional
	@PostMapping("/manager/absence/{id}/valider")
	public String valider(@PathVariable String emargementContext, @PathVariable("id") Absence absence) {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if(absenceEtudiantService.isTraitable(absence, contexteService.getcurrentContext())) {
			absenceEtudiantService.valider(absence, userAppRepository.findByEppnAndContextKey(auth.getName(), emargementContext));
			logService.log(ACTION.VALIDATE_ABSENCE, RETCODE.SUCCESS, absence.getPerson().getEppn(), auth.getName(), null, emargementContext, null);
		}
		return String.format("redirect:/%s/manager/absence/declarations", emargementContext);
	}

	@Transactional
	@PostMapping("/manager/absence/{id}/refuser")
	public String refuser(@PathVariable String emargementContext, @PathVariable("id") Absence absence, @RequestParam(required = false) String motifRefus) {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if(absenceEtudiantService.isTraitable(absence, contexteService.getcurrentContext())) {
			absenceEtudiantService.refuser(absence, userAppRepository.findByEppnAndContextKey(auth.getName(), emargementContext), motifRefus);
			logService.log(ACTION.REFUSE_ABSENCE, RETCODE.SUCCESS, absence.getPerson().getEppn(), auth.getName(), null, emargementContext, null);
		}
		return String.format("redirect:/%s/manager/absence/declarations", emargementContext);
	}
	
    @GetMapping(value = "/manager/absence", params = "form", produces = "text/html")
    public String createForm(Model uiModel) {
    	Absence absence = new Absence();
    	uiModel.addAttribute("absence", absence);
    	uiModel.addAttribute("motifAbsences", motifAbsenceRepository.findByIsActifTrueOrderByLibelle());
        return "manager/absence/create";
    }
    
    @GetMapping(value = "/manager/absence/{id}", params = "form", produces = "text/html")
    public String updateForm(@PathVariable("id") Absence absence, Model uiModel) {

    	uiModel.addAttribute("absence", absence);
    	uiModel.addAttribute("nomPrenom", ldapService.getPrenomNom(absence.getPerson().getEppn()));
    	uiModel.addAttribute("seId", absence.getId());
    	uiModel.addAttribute("typePj", "absence");
    	uiModel.addAttribute("motifAbsences", motifAbsenceRepository.findByIsActifTrueOrderByLibelle());
    	uiModel.addAttribute("attachments", absenceService.getPiecesJointesAbsence(absence));
        return "manager/absence/update";
    }
    
    @Transactional
    @PostMapping("/manager/absence/create")
    public String create(@PathVariable String emargementContext, @Valid Absence absence, BindingResult bindingResult, 
    		Model uiModel,  @RequestParam String strDateDebut, 
    		@RequestParam String strDateFin) throws ParseException, IOException {
    	Date dateDebut=new SimpleDateFormat("yyyy-MM-dd").parse(strDateDebut);
    	Date dateFin=new SimpleDateFormat("yyyy-MM-dd").parse(strDateFin);

        //Ajout des vérifications supplémentaires
        if(dateFin.before(dateDebut)) {
            bindingResult.rejectValue("dateFin", "error.dateFin",
                    "La date de fin ne peut pas être antérieur à la date de début");
        }
        if(dateDebut.equals(dateFin)) {
            if (absence.getHeureDebut().after(absence.getHeureFin()) || absence.getHeureDebut().equals(absence.getHeureFin())) {
                bindingResult.rejectValue("heureFin", "error.heureFin",
                        "L'heure de fin doit être postérieur à l'heure de début si les dates sont identiques");
            }
        }

    	Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (bindingResult.hasErrors()) {
            uiModel.addAttribute("motifAbsences", motifAbsenceRepository.findByIsActifTrueOrderByLibelle());

            // AJOUT : On renvoie les dates saisies pour que le formulaire ne soit pas vide
            uiModel.addAttribute("strDateDebut", strDateDebut);
            uiModel.addAttribute("strDateFin", strDateFin);
            return "manager/absence/create";

        }
        uiModel.asMap().clear();
        String eppn = absence.getPerson().getEppn();
        List<Person> persons = personRepository.findByEppn(eppn);
        absence.setDateDebut(dateDebut);
        absence.setDateFin(dateFin);
        absence.setContext(contexteService.getcurrentContext());
        absence.setDateModification(new Date());
        absence.setUserApp(userAppRepository.findByEppnAndContextKey(auth.getName(), emargementContext));
        
        if(!persons.isEmpty()) {
        	 Person p = persons.get(0);
        	 absence.setPerson(p);
        	 absenceRepository.save(absence);
        	 log.info("Nouvelle absence pour " + p.getEppn());
        	 absenceService.rattacherAbsence(absence);
        }else {
        	List<LdapUser> ldapUsers = ldapUserRepository.findByEppnEquals(eppn);
        	if(!ldapUsers.isEmpty()) {
        		LdapUser ldapUser = ldapUsers.get(0);
            	Person person = new Person();
            	person.setEppn(eppn);
            	if(ldapUser.getNumEtudiant() != null) {
                	person.setNumIdentifiant(ldapUser.getNumEtudiant());
                	person.setType("student");
            	}else {
            		person.setType("staff");
            	}
            	person.setCreatedAt(LocalDateTime.now());
            	personRepository.save(person);
            	absence.setPerson(person);
            	absenceRepository.save(absence);
        	}
        }
        if(absence.getFiles() != null && !absence.getFiles().isEmpty()) {
			for(MultipartFile file : absence.getFiles()) {
				if(file.getSize()>0) {
					StoredFile sf = new StoredFile();
					sf.setAbsence(absence);
					storedFileService.setStoredFile(sf, file, emargementContext, null);
					storedFileRepository.save(sf);
				}
			}
		}
        return String.format("redirect:/%s/manager/absence", emargementContext);
    }
    
    @PostMapping("/manager/absence/update/{id}")
    public String update(@PathVariable String emargementContext, @Valid Absence absence) throws IOException{
    	Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    	Absence absense_orig = absenceRepository.findById(absence.getId()).get();
    	absense_orig.setDateModification(new Date());
    	absense_orig.setCommentaire(absence.getCommentaire());
    	absense_orig.setMotifAbsence(absence.getMotifAbsence());
    	absense_orig.setUserApp(userAppRepository.findByEppnAndContextKey(auth.getName(), emargementContext));
        personRepository.save(absense_orig.getPerson());
    	absenceRepository.save(absense_orig);
        if(absence.getFiles() != null && !absence.getFiles().isEmpty()) {
			for(MultipartFile file : absence.getFiles()) {
				if(file.getSize()>0) {
					StoredFile sf = new StoredFile();
					sf.setAbsence(absense_orig);
					storedFileService.setStoredFile(sf, file, emargementContext, null);
					storedFileRepository.save(sf);
				}
			}
		}
    	if(OrigineAbsence.ETUDIANT.equals(absense_orig.getOrigine()) && !StatutValidation.VALIDEE.equals(absense_orig.getStatutValidation())) {
    		return String.format("redirect:/%s/manager/absence/declarations?statut=%s", emargementContext, absense_orig.getStatutValidation().name());
    	}
    	return String.format("redirect:/%s/manager/absence", emargementContext);
    }

    @Transactional
    @PostMapping(value = "/manager/absence/{id}")
    public String delete(@PathVariable String emargementContext, @PathVariable("id") Absence absence) {
    	Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    	DateFormat df = new SimpleDateFormat("HH:mm");
		LocalTime heureDebut = LocalTime.parse(df.format(absence.getHeureDebut()));
		LocalTime heureFin = LocalTime.parse(df.format(absence.getHeureFin()));
		List<TagCheck> tcs = tagCheckRepository.findByDates(absence.getPerson().getEppn(), absence.getDateDebut(), absence.getDateFin(), heureDebut, heureFin);
		if (!tcs.isEmpty()) {
			for (TagCheck tc : tcs) {
				tc.setAbsence(null);
				tagCheckRepository.save(tc);
			}
		}
    	storedFileService.deleteAllStoredFiles(absence);
    	tagCheckService.deleteAbsence(absence);
    	absenceRepository.delete(absence);
    	logService.log(ACTION.DELETE_ABSENCE, RETCODE.SUCCESS, absence.getPerson().getEppn(), auth.getName(), null, emargementContext, null);

        return String.format("redirect:/%s/manager/absence", emargementContext);
    }
    
    @GetMapping(value = "/manager/absence/motifs", produces = "text/html")
    public String search(Model uiModel, @RequestParam(required=false) String statut, @RequestParam(required=false) String type) {
    	
    	if(statut!= null && type != null) {
    		uiModel.addAttribute("motifAbsences", motifAbsenceRepository.findByIsActifTrueAndStatutAbsenceAndTypeAbsenceOrderByLibelle(StatutAbsence.valueOf(statut), TypeAbsence.valueOf(type)));
    	}else if(statut == null && type != null) {
    		uiModel.addAttribute("motifAbsences", motifAbsenceRepository.findByIsActifTrueAndTypeAbsenceOrderByLibelle(TypeAbsence.valueOf(type)));
    	}else if(statut != null && type == null) {
    		uiModel.addAttribute("motifAbsences", motifAbsenceRepository.findByIsActifTrueAndStatutAbsenceOrderByLibelle(StatutAbsence.valueOf(statut)));
    	}
    	return "manager/absence/selectMotifs";
    	
    }
    
	@Transactional
	@PostMapping("/manager/absence/storedFile/delete/{id}")
	public String deleteAbsence(@PathVariable String emargementContext, @PathVariable("id") Long storedFileId,
			final RedirectAttributes redirectAttributes) {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();

		StoredFile storedFile = storedFileRepository.findById(storedFileId).get();
		Absence absence = storedFile.getAbsence();
		storedFileRepository.delete(storedFile);
		logService.log(ACTION.DELETE_STOREDFILE, RETCODE.SUCCESS, storedFile.getFilename(), auth.getName(), null,
					emargementContext, null);
		redirectAttributes.addFlashAttribute("successMessage", true);
		return String.format("redirect:/%s/manager/absence/%s?form", emargementContext,
				absence.getId());
	}
}

