package org.esupportail.emargement.web.manager;

import javax.annotation.Resource;
import javax.validation.Valid;

import org.esupportail.emargement.annotations.HelpPage;
import org.esupportail.emargement.domain.TagTransfert;
import org.esupportail.emargement.services.AppliConfigService;
import org.esupportail.emargement.services.TagTransfertService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/{emargementContext}")
@PreAuthorize(value="@userAppService.isAdmin()")
@HelpPage("tagTransfert")
public class TagTransfertController {

	private final Logger log = LoggerFactory.getLogger(getClass());

	@Resource
	TagTransfertService tagTransfertService;

	@Resource
	AppliConfigService appliConfigService;

	@ModelAttribute("active")
	public static String getActiveMenu() {
		return "tagTransfert";
	}

	@GetMapping(value = "/manager/tagTransfert")
	public String list(@PathVariable String emargementContext, Model uiModel,
			@PageableDefault(size = 20, direction = Direction.ASC, sort = "libelleTag") Pageable pageable) {
		String disabled = redirectIfDisabled(emargementContext);
		if (disabled != null) {
			return disabled;
		}
		uiModel.addAttribute("tagTransfertPage", tagTransfertService.getTagTransferts(pageable));
		return "manager/tagTransfert/list";
	}

	@GetMapping(value = "/manager/tagTransfert", params = "form", produces = "text/html")
	public String createForm(@PathVariable String emargementContext, Model uiModel) {
		String disabled = redirectIfDisabled(emargementContext);
		if (disabled != null) {
			return disabled;
		}
		uiModel.addAttribute("tagTransfert", new TagTransfert());
		return "manager/tagTransfert/create";
	}

	@PostMapping("/manager/tagTransfert/create")
	public String create(@PathVariable String emargementContext, @Valid TagTransfert tagTransfert,
			BindingResult bindingResult, Model uiModel) {
		String disabled = redirectIfDisabled(emargementContext);
		if (disabled != null) {
			return disabled;
		}
		if (bindingResult.hasErrors()) {
			uiModel.addAttribute("tagTransfert", tagTransfert);
			return "manager/tagTransfert/create";
		}
		TagTransfert created = tagTransfertService.createTagTransfert(tagTransfert);
		log.info("Création du service de transfert {} ({})", created.getLibelleTag(), created.getCodeTag());
		return String.format("redirect:/%s/manager/tagTransfert", emargementContext);
	}

	@GetMapping(value = "/manager/tagTransfert/{id}", params = "form", produces = "text/html")
	public String updateForm(@PathVariable String emargementContext, @PathVariable Long id, Model uiModel) {
		String disabled = redirectIfDisabled(emargementContext);
		if (disabled != null) {
			return disabled;
		}
		TagTransfert tagTransfert = tagTransfertService.getTagTransfert(id);
		if (tagTransfert == null) {
			return String.format("redirect:/%s/manager/tagTransfert", emargementContext);
		}
		uiModel.addAttribute("tagTransfert", tagTransfert);
		return "manager/tagTransfert/update";
	}

	@PostMapping("/manager/tagTransfert/update/{id}")
	public String update(@PathVariable String emargementContext, @PathVariable Long id, @Valid TagTransfert tagTransfert,
			BindingResult bindingResult, Model uiModel) {
		String disabled = redirectIfDisabled(emargementContext);
		if (disabled != null) {
			return disabled;
		}
		if (bindingResult.hasErrors()) {
			tagTransfert.setId(id);
			uiModel.addAttribute("tagTransfert", tagTransfert);
			return "manager/tagTransfert/update";
		}
		TagTransfert updated = tagTransfertService.updateTagTransfert(id, tagTransfert);
		if (updated == null) {
			return String.format("redirect:/%s/manager/tagTransfert", emargementContext);
		}
		log.info("Modification du service de transfert {} ({})", updated.getLibelleTag(), updated.getCodeTag());
		return String.format("redirect:/%s/manager/tagTransfert", emargementContext);
	}

	@PostMapping(value = "/manager/tagTransfert/{id}")
	public String delete(@PathVariable String emargementContext, @PathVariable Long id, final RedirectAttributes redirectAttributes) {
		String disabled = redirectIfDisabled(emargementContext);
		if (disabled != null) {
			return disabled;
		}
		TagTransfert tagTransfert = tagTransfertService.getTagTransfert(id);
		if (tagTransfert == null) {
			redirectAttributes.addFlashAttribute("error", "notFound");
			return String.format("redirect:/%s/manager/tagTransfert", emargementContext);
		}
		try {
			tagTransfertService.deleteTagTransfert(tagTransfert);
			log.info("Suppression du service de transfert {} ({})", tagTransfert.getLibelleTag(), tagTransfert.getCodeTag());
		} catch (Exception e) {
			log.info("Suppression du service de transfert impossible car utilisé : {}", tagTransfert.getLibelleTag(), e);
			redirectAttributes.addFlashAttribute("item", tagTransfert.getLibelleTag());
			redirectAttributes.addFlashAttribute("error", "constrainttError");
		}
		return String.format("redirect:/%s/manager/tagTransfert", emargementContext);
	}

	private String redirectIfDisabled(String emargementContext) {
		if (!appliConfigService.isTransfertEnabled(emargementContext)) {
			return String.format("redirect:/%s/dashboard", emargementContext);
		}
		return null;
	}
}
