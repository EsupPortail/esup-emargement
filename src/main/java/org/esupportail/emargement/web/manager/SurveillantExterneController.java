package org.esupportail.emargement.web.manager;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import javax.annotation.Resource;

import org.esupportail.emargement.annotations.HelpPage;
import org.esupportail.emargement.domain.InvitationExterne;
import org.esupportail.emargement.domain.SessionEpreuve;
import org.esupportail.emargement.domain.SessionLocation;
import org.esupportail.emargement.domain.SurveillantExterne;
import org.esupportail.emargement.repositories.ContextRepository;
import org.esupportail.emargement.services.AppliConfigService;
import org.esupportail.emargement.repositories.InvitationExterneRepository;
import org.esupportail.emargement.repositories.SessionEpreuveRepository;
import org.esupportail.emargement.repositories.SessionLocationRepository;
import org.esupportail.emargement.repositories.SurveillantExterneRepository;
import org.esupportail.emargement.services.SurveillantExterneService;
import org.esupportail.emargement.utils.AccesExterneUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@HelpPage("surveillantExterne")
@RequestMapping("/{emargementContext}/manager/surveillantExterne")
@PreAuthorize(value = "@userAppService.isAdmin() or @userAppService.isManager()")
public class SurveillantExterneController {

	@Resource
	SurveillantExterneService surveillantExterneService;

	@Resource
	SurveillantExterneRepository surveillantExterneRepository;

	@Resource
	InvitationExterneRepository invitationExterneRepository;

	@Resource
	SessionLocationRepository sessionLocationRepository;

	@Resource
	SessionEpreuveRepository sessionEpreuveRepository;

	@Resource
	ContextRepository contextRepository;

	@Resource
	AppliConfigService appliConfigService;

	/** Écran invisible (404) tant que l'option n'est pas activée dans le contexte. */
	@org.springframework.web.bind.annotation.ModelAttribute
	public void verifierOption(@PathVariable String emargementContext) {
		if (!appliConfigService.isSurveillantExterneEnabled(contextRepository.findByContextKey(emargementContext).getId())) {
			throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
		}
	}

	@GetMapping
	public String liste(@PathVariable String emargementContext, @RequestParam(required = false) Long seid,
			@RequestParam(required = false) Long depuis, Model model) {
		Long contextId = contextRepository.findByContextKey(emargementContext).getId();
		SessionEpreuve sessionEpreuve = seid == null ? null : sessionEpreuveRepository.findById(seid)
				.orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
						org.springframework.http.HttpStatus.NOT_FOUND));
		List<SurveillantExterne> surveillants = surveillantExterneRepository
				.findByContextIdOrderByNomAscPrenomAsc(contextId);
		Map<SurveillantExterne, List<InvitationExterne>> invitations = new LinkedHashMap<>();
		Map<Long, SessionLocation> salles = new LinkedHashMap<>();
		for (SurveillantExterne surveillant : surveillants) {
			List<InvitationExterne> list = new java.util.ArrayList<>();
			for (InvitationExterne i : invitationExterneRepository.findBySurveillantOrderByDateCreationDesc(surveillant)) {
				SessionLocation sl = sessionLocationRepository.findById(i.getSessionLocationId()).orElse(null);
				if (sessionEpreuve != null && (sl == null || !sl.getSessionEpreuve().getId().equals(seid))) {
					continue;
				}
				list.add(i);
				if (sl != null) {
					salles.put(sl.getId(), sl);
				}
			}
			if (sessionEpreuve == null || !list.isEmpty()) {
				invitations.put(surveillant, list);
			}
		}
		model.addAttribute("active", "tagChecker");
		model.addAttribute("invitations", invitations);
		model.addAttribute("salles", salles);
		model.addAttribute("now", new Date());
		// Personnes déjà connues (hors comptes rattachés) : proposées pour éviter de les ressaisir
		model.addAttribute("connus", surveillants.stream().filter(p -> !p.isRattache())
				.collect(java.util.stream.Collectors.toList()));
		model.addAttribute("seid", seid);
		model.addAttribute("depuis", depuis);
		model.addAttribute("sessionEpreuve", sessionEpreuve);
		model.addAttribute("sessionLocations", sessionEpreuve != null
				? sessionLocationRepository.findBySessionEpreuveIdOrderByPriorite(seid)
				: sessionLocationRepository.findAVenir(contextId, AccesExterneUtils.debut(new Date())));
		return "manager/surveillantExterne/list";
	}

	@PostMapping("/inviter")
	public String inviter(@PathVariable String emargementContext, @RequestParam String nom,
			@RequestParam String prenom, @RequestParam String email, @RequestParam Long sessionLocationId,
			@RequestParam(required = false) Long seid, RedirectAttributes redirectAttributes) {
		return envoyer(emargementContext, seid, redirectAttributes,
				() -> surveillantExterneService.inviter(emargementContext, nom, prenom, email, sessionLocationId));
	}

	@PostMapping("/renvoyer/{id}")
	public String renvoyer(@PathVariable String emargementContext, @PathVariable Long id,
			@RequestParam(required = false) Long seid, RedirectAttributes redirectAttributes) {
		return envoyer(emargementContext, seid, redirectAttributes,
				() -> surveillantExterneService.renvoyer(emargementContext, id));
	}

	@PostMapping("/revoquer/{id}")
	public String revoquer(@PathVariable String emargementContext, @PathVariable Long id,
			@RequestParam(required = false) Long seid) {
		surveillantExterneService.revoquer(emargementContext, id);
		return retour(emargementContext, seid);
	}

	@PostMapping("/supprimer/{id}")
	public String supprimer(@PathVariable String emargementContext, @PathVariable Long id,
			@RequestParam(required = false) Long seid, RedirectAttributes redirectAttributes) {
		try {
			surveillantExterneService.supprimer(emargementContext, id);
			redirectAttributes.addFlashAttribute("message", "Personne supprimée.");
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("erreur", e.getMessage());
		}
		return retour(emargementContext, seid);
	}

	@PostMapping("/rattacher/{id}")
	public String rattacher(@PathVariable String emargementContext, @PathVariable Long id,
			@RequestParam String eppn, @RequestParam(required = false) Long seid,
			RedirectAttributes redirectAttributes) {
		try {
			surveillantExterneService.rattacherCompte(emargementContext, id, eppn);
			redirectAttributes.addFlashAttribute("message", "Compte rattaché.");
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("erreur", e.getMessage());
		}
		return retour(emargementContext, seid);
	}

	private String envoyer(String emargementContext, Long seid, RedirectAttributes redirectAttributes,
			Supplier<SurveillantExterneService.Envoi> action) {
		try {
			SurveillantExterneService.Envoi envoi = action.get();
			if (envoi.isMailEnvoye()) {
				redirectAttributes.addFlashAttribute("message", "Invitation envoyée.");
			} else {
				redirectAttributes.addFlashAttribute("lien", envoi.getLien());
			}
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("erreur", e.getMessage());
		}
		return retour(emargementContext, seid);
	}

	private String retour(String emargementContext, Long seid) {
		return "redirect:/" + emargementContext + "/manager/surveillantExterne" + (seid != null ? "?seid=" + seid : "");
	}
}
