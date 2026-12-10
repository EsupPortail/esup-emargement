package org.esupportail.emargement.web.user;

import java.io.IOException;
import java.io.InputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;

import org.esupportail.emargement.annotations.HelpPage;
import org.esupportail.emargement.beans.ParticipantStart;
import org.esupportail.emargement.domain.Context;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.domain.TagCheck.TypeEmargement;
import org.esupportail.emargement.domain.TagChecker;
import org.esupportail.emargement.repositories.ContextRepository;
import org.esupportail.emargement.repositories.MotifAbsenceRepository;
import org.esupportail.emargement.repositories.SessionEpreuveRepository;
import org.esupportail.emargement.repositories.TagCheckRepository;
import org.esupportail.emargement.repositories.TagCheckerRepository;
import org.esupportail.emargement.services.AbsenceEtudiantService;
import org.esupportail.emargement.services.AppliConfigService;
import org.esupportail.emargement.services.CalendarService;
import org.esupportail.emargement.services.LogService;
import org.esupportail.emargement.services.LogService.ACTION;
import org.esupportail.emargement.services.LogService.RETCODE;
import org.esupportail.emargement.services.UserService;
import org.esupportail.emargement.utils.ToolUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.google.zxing.WriterException;

@Controller
@RequestMapping("/{emargementContext}")
@PreAuthorize(value="@userAppService.isAdmin() or @userAppService.isManager() or @userAppService.isSupervisor() or  @userAppService.isUser()")
@HelpPage("user")
public class UserController {
	
	@Resource
	UserService userService;
	
	@Resource
	CalendarService calendarService;
	
	@Resource
	LogService logService;
	
	@Resource
	AppliConfigService appliConfigService;
	
	@Autowired
	ContextRepository contextRepository;

	@Autowired	
	TagCheckRepository tagCheckRepository;
	
	@Autowired	
	TagCheckerRepository tagCheckerRepository;
	
	@Autowired	
	SessionEpreuveRepository sessionEpreuveRepository;
	
	@Autowired
	ToolUtil toolUtil;

	@Autowired
	AbsenceEtudiantService absenceEtudiantService;

	@Autowired
	MotifAbsenceRepository motifAbsenceRepository;

	private final Logger log = LoggerFactory.getLogger(getClass());
	
    @ModelAttribute("qrcodeChange")
    public Integer qrcodeChange() {
    	String qrcodeChange = appliConfigService.getQrCodeChange();
        return Integer.valueOf(qrcodeChange)*1000;
    }
	
	@ModelAttribute("active")
	public String getActiveMenu() {
		return "user";
	}

	@GetMapping(value = "/user")
	public String list(@PathVariable String emargementContext, Model model, @PageableDefault(size = 10, direction = Direction.DESC, sort = "sessionEpreuve.dateExamen")  Pageable pageable, 
			@RequestParam(required = false) String sessionToken, @RequestParam(required = false, defaultValue = "") String scanClass,
			@RequestParam(required = false) String tab) throws ParseException{
		
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
	    String eppn = auth.getName();
	    LocalDate today = LocalDate.now();
	    ParticipantStart start = calendarService.defaultParticipantStart(eppn, today);
	    
	    model.addAttribute("participantView", start.getView());
	    model.addAttribute("participantDate", start.getDate().toString());   // yyyy-MM-dd
		LocalTime now = LocalTime.now();
		SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
		Date date = dateFormat.parse(dateFormat.format(new Date()));
		if(sessionToken!=null) {
			boolean isAlreadyBadged = false;
			boolean isSessionExpired = true;
			boolean isHourOk = false;
			TagCheck tc = tagCheckRepository.findTagCheckBysessionTokenEqualsAndPersonEppnEquals(sessionToken, eppn);
			model.addAttribute("se", tc.getSessionEpreuve());
			if(tc.getSessionLocationBadged()!=null) {
				isAlreadyBadged = true;
			}
			Long verifySe = null;
			Long seId = tc.getSessionEpreuve().getId();
			Date dateFin = tc.getSessionEpreuve().getDateFin();
			if(appliConfigService.beforeStartEmargerLink()) {
				if(dateFin != null) {
					verifySe = sessionEpreuveRepository.checkIsBeforeSessionWithDateFin(eppn, date, date, now, seId);
				}else {
					verifySe = sessionEpreuveRepository.checkIsBeforeSession(eppn, date, now, seId);
				}
			}else {
				if(dateFin != null) {
					verifySe = sessionEpreuveRepository.checkIsBeforeFinWithDateFin(eppn, date, date, now, seId);
				}else {
					verifySe = sessionEpreuveRepository.checkIsBeforeFin(eppn, date, now, seId);
				}
			}
			
			if(verifySe >0) {
				isSessionExpired = false;
			}else {
				Long check = null;
				if(dateFin != null) {
					check = sessionEpreuveRepository.checkIsBeforeConvocationWithDateFin(eppn, date, date, now, seId);
				}else {
					check = sessionEpreuveRepository.checkIsBeforeConvocation(eppn, date, now, seId);
				}
				if(check > 0) {
					isHourOk = true;
					logService.log(ACTION.REPORT_LINK_TOO_SOON, RETCODE.SUCCESS, "Session : " + tc.getSessionEpreuve().getNomSessionEpreuve(), eppn, null, emargementContext, null);
				}else {
					logService.log(ACTION.REPORT_LINK_TOO_LATE, RETCODE.SUCCESS, "Session : " + tc.getSessionEpreuve().getNomSessionEpreuve(), eppn, null, emargementContext, null);
				}
			}
			model.addAttribute("isAlReadybadged", isAlreadyBadged);
			model.addAttribute("sessionToken", sessionToken);
			model.addAttribute("isSessionExpired", isSessionExpired);
			model.addAttribute("isHourOk", isHourOk);
		}
		model.addAttribute("isSessionQrCodeEnabled", appliConfigService.isSessionQrCodeEnabled());
		Page<TagCheck> tagChecksPage = userService.getTagChecks(date, pageable);
		model.addAttribute("tagChecksPage", tagChecksPage);
		Context ctx = contextRepository.findByKey(emargementContext);
		boolean isAbsenceEtudiantEnabled = absenceEtudiantService.isEnabled(ctx);
		if(isAbsenceEtudiantEnabled) {
			if(tagChecksPage != null) {
				model.addAttribute("absenceDeclarations", absenceEtudiantService.getDeclarationsEnCours(ctx, auth.getName(), tagChecksPage.getContent()));
			}
			model.addAttribute("mesDeclarations", absenceEtudiantService.getDeclarationsEtudiant(ctx, auth.getName()));
			model.addAttribute("absenceDateMinFin", absenceEtudiantService.getDateMinFin(ctx));
			model.addAttribute("absenceJustificatifObligatoire", appliConfigService.isAbsenceEtudiantJustificatifObligatoire(ctx));
			model.addAttribute("absenceMaxFileBytes", absenceEtudiantService.getTailleMaxFichier());
			model.addAttribute("absenceMaxFileLabel", absenceEtudiantService.getTailleMaxFichierLibelle());
			model.addAttribute("motifsAbsenceEtudiant", motifAbsenceRepository.findByIsActifTrueAndIsEtudiantVisibleTrueOrderByLibelle());
		}
		model.addAttribute("eppn64", toolUtil.encodeToBase64(auth.getName()));
		model.addAttribute("scanClass", scanClass);
		model.addAttribute("currentTab", tab!=null? tab : "calendar");
		model.addAttribute("isAbsenceEtudiantEnabled", isAbsenceEtudiantEnabled);
		return "user/list";
	}
	
	@PostMapping(value = "/user/isPresent")
	public String isPresent(@PathVariable String emargementContext, @RequestParam(required = true)  
			 String sessionToken, final RedirectAttributes redirectAttributes) throws ParseException {
		
		if(sessionToken != null) {
			Authentication auth = SecurityContextHolder.getContext().getAuthentication();
			if(auth != null) {
				String eppn = auth.getName();
				if(tagCheckRepository.countTagCheckBysessionTokenEqualsAndPersonEppnEquals(sessionToken, eppn) == 1){
					TagCheck tc = tagCheckRepository.findTagCheckBysessionTokenEqualsAndPersonEppnEquals(sessionToken, eppn);
					//On regarde l'heure
					LocalTime now = LocalTime.now();
					SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
					Date date = dateFormat.parse(dateFormat.format(new Date()));
					Long verifySe = null;
					Long seId = tc.getSessionEpreuve().getId();
					Date dateFin = tc.getSessionEpreuve().getDateFin();
					if(appliConfigService.beforeStartEmargerLink()) {
						if(dateFin != null) {
							verifySe = sessionEpreuveRepository.checkIsBeforeSessionWithDateFin(eppn, date, date, now, seId);
						}else {
							verifySe = sessionEpreuveRepository.checkIsBeforeSession(eppn, date, now, seId);
						}
					}else {
						if(dateFin != null) {
							verifySe = sessionEpreuveRepository.checkIsBeforeFinWithDateFin(eppn, date, date, now, seId);
						}else {
							verifySe = sessionEpreuveRepository.checkIsBeforeFin(eppn, date, now, seId);
						}
					}
					if(verifySe >0) {
						if (tc.getSessionLocationBadged()!=null) {
							redirectAttributes.addFlashAttribute("alReadyPresent", "alReadyPresent");
						}else {
							String [] splitToken = sessionToken.split("token");
							if(splitToken.length > 0) {
								TagChecker tcer  = tagCheckerRepository.findById(Long.valueOf(splitToken[0])).get();
								tc.setTagChecker(tcer);
							}
							tc.setTypeEmargement(TypeEmargement.LINK);
							tc.setTagDate(new Date());
							tc.setSessionLocationBadged(tc.getSessionLocationExpected());
							tagCheckRepository.save(tc);
							redirectAttributes.addFlashAttribute("msgTokenOk", "msgTokenOk");
						}
					}else {
						redirectAttributes.addFlashAttribute("msgTokenNotOk", "msgTokenNotOk");
					}
				}
			}
		}
		
		return String.format("redirect:/%s/user" , emargementContext);
	}
	
	@GetMapping(value = "/user/{id}", produces = "text/html")
    public String show(@PathVariable String emargementContext, @PathVariable Long id, Model uiModel) {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		Context ctx = contextRepository.findByKey(emargementContext);
		boolean isAbsenceEtudiantEnabled = absenceEtudiantService.isEnabled(ctx);
		List<TagCheck> tagChecks = new ArrayList<>();
		TagCheck tagCheck = tagCheckRepository.findById(id).get();
		tagChecks.add(tagCheck);
        uiModel.addAttribute("tc", tagCheck);
        uiModel.addAttribute("isUserQrCodeEnabled", appliConfigService.isUserQrCodeEnabled());
        uiModel.addAttribute("isAbsenceEtudiantEnabled", isAbsenceEtudiantEnabled);
        uiModel.addAttribute("absenceDeclarations", absenceEtudiantService.getDeclarationsEnCours(ctx, auth.getName(), tagChecks));
        return "user/show";
    }

	@GetMapping("/user/qrCode/{eppn}/{id}")
    @ResponseBody
    public String getQrCode(@PathVariable String emargementContext, @PathVariable String eppn, @PathVariable Long id, 
    		HttpServletResponse response) throws WriterException, IOException {
		Context ctx = contextRepository.findByKey(emargementContext);
		String timestamp = Long.toString(System.currentTimeMillis() / 1000);
		String qrCodeString = "true," + eppn + "," + id + "," + eppn + ",qrcode@@@" + timestamp + "@@@" + ctx.getId();
		String enocdedQrCode = toolUtil.encodeToBase64(qrCodeString);
		InputStream inputStream = toolUtil.generateQRCodeImage("qrcodeUser".concat(enocdedQrCode), 350, 350);
        response.setContentType(MediaType.IMAGE_JPEG_VALUE);
        String base64Image = toolUtil.getBase64ImgFromInputStream(inputStream);
        return base64Image;
    }
	
    @GetMapping(value="/user/calendar/events", headers = "Accept=application/json; charset=utf-8")
    @ResponseBody
    public String searchLdap(@PathVariable String emargementContext, @RequestParam String start, @RequestParam String end, 
    		@RequestParam(required = false) String view) {
    	String flexJsonString = "aucune donnée à récupérer";
		try {
			flexJsonString = calendarService.getParticipantEvents(start, end);
		} catch (Exception e) {
			log.warn("Impossible de récupérer les évènements calendrier du contexte " + emargementContext , e);
		}
    	return flexJsonString;
    }
}
