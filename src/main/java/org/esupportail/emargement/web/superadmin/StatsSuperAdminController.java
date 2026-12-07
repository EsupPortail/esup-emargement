package org.esupportail.emargement.web.superadmin;

import javax.annotation.Resource;

import org.esupportail.emargement.annotations.HelpPage;
import org.esupportail.emargement.services.SessionEpreuveService;
import org.esupportail.emargement.services.StatConnexionService;
import org.esupportail.emargement.services.StatsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping("/{emargementContext}")
@PreAuthorize(value = "@userAppService.isSuperAdmin()")
@HelpPage("stats")
public class StatsSuperAdminController {

	private final Logger log = LoggerFactory.getLogger(getClass());

	@Resource
	StatsService statsService;

	@Resource
	SessionEpreuveService sessionEpreuveService;

	@Resource
	StatConnexionService statConnexionService;

	@ModelAttribute("active")
	public String getActiveMenu() {
		return "stats";
	}

	@GetMapping(value = "/superadmin/stats")
	public String list(@PathVariable String emargementContext, Model model, @RequestParam(required = false) String anneeUniv,
			@RequestParam(required = false) String ctx) {
		if (anneeUniv == null) {
			anneeUniv = String.valueOf(sessionEpreuveService.getCurrentanneUniv());
		}
		model.addAttribute("years", sessionEpreuveService.getYears(emargementContext));
		model.addAttribute("currentAnneeUniv", anneeUniv);
		boolean statsConnexionEnabled = statConnexionService.isEnabled();
		model.addAttribute("statsConnexionEnabled", statsConnexionEnabled);
		model.addAttribute("statContexts", statsConnexionEnabled ? statConnexionService.getContexts() : java.util.Collections.emptyList());
		model.addAttribute("currentStatContext", ctx != null ? ctx : "");
		return "superadmin/stats/index";
	}

	@GetMapping(value = "superadmin/stats/json", headers = "Accept=application/json; charset=utf-8")
	@ResponseBody
	public String getStats(@RequestParam String type, @RequestParam(required = false) String anneeUniv,
			@RequestParam(required = false) String param) {
		try {
			String json = statsService.getStatsSuperAdmin(type, anneeUniv, param);
			return json != null ? json : "{}";
		} catch (Exception e) {
			log.warn("Impossible de récupérer les statistiques " + type, e);
			return "{}";
		}
	}
}
