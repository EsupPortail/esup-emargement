package org.esupportail.emargement.web.manager;

import java.util.List;

import javax.annotation.Resource;

import org.esupportail.emargement.services.AppliConfigService;
import org.esupportail.emargement.services.TagTransfertEtudiantSessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/{emargementContext}")
@PreAuthorize(value="@userAppService.isAdmin() or @userAppService.isManager()")
public class TransfertController {

	@Resource
	TagTransfertEtudiantSessionService tagTransfertEtudiantSessionService;

	@Resource
	AppliConfigService appliConfigService;

	private final Logger log = LoggerFactory.getLogger(getClass());

    @PostMapping("/manager/transferts")
    public String createTransferts(@PathVariable String emargementContext, @RequestParam("idListTagChecks") List<Long> tagCheckIds,
    		@RequestParam("id") Long tagTransfertId, @RequestParam String searchUrl, RedirectAttributes redirectAttributes) {
    	if (!appliConfigService.isTransfertEnabled(emargementContext)) {
    		return String.format("redirect:/%s/manager/assiduite%s", emargementContext, searchUrl);
    	}
    	try {
    		int nb = tagTransfertEtudiantSessionService.createTagTransfertEtudiantSessions(tagCheckIds, tagTransfertId);
			log.info("Création des transferts vers le tag " + tagTransfertId + " : " + nb + " transferts créés");
    	} catch (Exception e) {
    		log.error("Erreur lors de la création des transferts vers le tag " + tagTransfertId, e);
    	}
        return String.format("redirect:/%s/manager/assiduite%s", emargementContext, searchUrl);
    }

    @PostMapping("/manager/transferts/delete")
    public String deleteTransferts(@PathVariable String emargementContext, @RequestParam("idListTagChecks") List<Long> tagCheckIds,
    		@RequestParam(value = "id", required = false) Long tagTransfertId, @RequestParam String searchUrl) {
    	if (!appliConfigService.isTransfertEnabled(emargementContext)) {
    		return String.format("redirect:/%s/manager/assiduite%s", emargementContext, searchUrl);
    	}
    	try {
    		int nb = tagTransfertEtudiantSessionService.deleteTagTransfertEtudiantSessions(tagCheckIds, tagTransfertId);
    		log.info("Annulation des transferts : " + nb + " transferts supprimés");
    	} catch (Exception e) {
    		log.error("Erreur lors de l'annulation des transferts", e);
    	}
        return String.format("redirect:/%s/manager/assiduite%s", emargementContext, searchUrl);
    }

    @PostMapping("/manager/transferts/manual")
    public String transfererManuellement(@PathVariable String emargementContext, @RequestParam("idListTagChecks") List<Long> tagCheckIds,
    		@RequestParam("id") Long tagTransfertId, @RequestParam String searchUrl) {
    	if (!appliConfigService.isTransfertEnabled(emargementContext)) {
    		return String.format("redirect:/%s/manager/assiduite%s", emargementContext, searchUrl);
    	}
    	try {
    		int nb = tagTransfertEtudiantSessionService.transfererManuellement(tagCheckIds, tagTransfertId);
    		log.info("Transfert manuel vers le tag " + tagTransfertId + " : " + nb + " transferts passés à " + TagTransfertEtudiantSessionService.STATUT_TRANSFERE);
    	} catch (Exception e) {
    		log.error("Erreur lors du transfert manuel vers le tag " + tagTransfertId, e);
    	}
        return String.format("redirect:/%s/manager/assiduite%s", emargementContext, searchUrl);
    }

}
