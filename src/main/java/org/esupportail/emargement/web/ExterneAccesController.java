package org.esupportail.emargement.web;

import java.util.ArrayList;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.esupportail.emargement.domain.InvitationExterne;
import org.esupportail.emargement.domain.SurveillantExterne;
import org.esupportail.emargement.repositories.ContextRepository;
import org.esupportail.emargement.security.ExterneUserDetails;
import org.esupportail.emargement.services.SurveillantExterneService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/** Accès public par lien d'invitation. */
@Controller
public class ExterneAccesController {

	private final Logger log = LoggerFactory.getLogger(getClass());

	@Resource
	SurveillantExterneService surveillantExterneService;

	@Resource
	ContextRepository contextRepository;

	/** Ne connecte pas : les antivirus de messagerie visitent les liens. */
	@GetMapping("/acces-externe/{token}")
	public String confirmer(@PathVariable String token, Model model, HttpServletResponse response) {
		response.setHeader("Cache-Control", "no-store");
		model.addAttribute("active", "externe");
		model.addAttribute("valide", surveillantExterneService.trouverParToken(token) != null);
		model.addAttribute("token", token);
		return "externe/acces";
	}

	@PostMapping("/acces-externe/{token}")
	public String connecter(@PathVariable String token, HttpServletRequest request) {
		InvitationExterne invitation = surveillantExterneService.trouverParToken(token);
		if (invitation == null) {
			return "redirect:/acces-externe/" + token;
		}
		SurveillantExterne surveillant = invitation.getSurveillant();
		String contextKey = contextRepository.findByContextId(surveillant.getContextId()).getKey();
		ExterneUserDetails user = new ExterneUserDetails(surveillant.getEppn(),
				surveillant.getPrenom() + " " + surveillant.getNom(), contextKey, surveillant.getContextId(),
				invitation.getId());
		Authentication actuelle = SecurityContextHolder.getContext().getAuthentication();
		if (actuelle != null && actuelle.getPrincipal() instanceof ExterneUserDetails
				&& ((ExterneUserDetails) actuelle.getPrincipal()).getUsername().equals(surveillant.getEppn())) {
			// Même personne : on ajoute la salle à sa session
			((ExterneUserDetails) actuelle.getPrincipal()).ajouterInvitation(invitation.getId());
			request.getSession(true).setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
					SecurityContextHolder.getContext());
		} else {
			// Autre personne ou compte CAS : nouvelle session, rien n'est repris
			HttpSession ancienne = request.getSession(false);
			if (ancienne != null) {
				ancienne.invalidate();
			}
			SecurityContext context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(new UsernamePasswordAuthenticationToken(user, null,
					new ArrayList<>(user.getContextAuthorities().get(contextKey))));
			SecurityContextHolder.setContext(context);
			request.getSession(true).setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
					context);
		}
		surveillantExterneService.marquerUtilisation(invitation);
		log.info("Connexion du surveillant externe {} (invitation {})", surveillant.getEppn(), invitation.getId());
		return "redirect:/" + contextKey + "/externe/presence?invitation=" + invitation.getId();
	}
}
