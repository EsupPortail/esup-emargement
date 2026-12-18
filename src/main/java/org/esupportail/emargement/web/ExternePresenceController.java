package org.esupportail.emargement.web;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;

import org.esupportail.emargement.domain.InvitationExterne;
import org.esupportail.emargement.domain.SessionEpreuve;
import org.esupportail.emargement.domain.SessionLocation;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.security.ExterneUserDetails;
import org.esupportail.emargement.services.AppliConfigService;
import org.esupportail.emargement.services.SurveillantExterneService;
import org.esupportail.emargement.services.TagCheckService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.pdf.PdfWriter;

/** Seule page accessible à un surveillant externe : la liste de ses salles. */
@Controller
@RequestMapping("/{emargementContext}/externe")
public class ExternePresenceController {

	@Resource
	SurveillantExterneService surveillantExterneService;

	@Resource
	AppliConfigService appliConfigService;

	@Resource
	TagCheckService tagCheckService;

	@GetMapping("/presence")
	public String liste(@PathVariable String emargementContext,
			@RequestParam(required = false) Long invitation, @RequestParam(required = false) String vue,
			@AuthenticationPrincipal ExterneUserDetails user, Model model,
			javax.servlet.http.HttpSession session) {
		// La vue choisie est mémorisée : les pointages (POST + redirection) la conservent
		if (vue != null) {
			session.setAttribute("externeVue", vue);
		} else {
			vue = (String) session.getAttribute("externeVue");
		}
		List<InvitationExterne> actives = new ArrayList<>();
		Map<Long, SessionLocation> salles = new LinkedHashMap<>();
		for (Long id : user.getInvitationIds()) {
			try {
				InvitationExterne active = surveillantExterneService.invitationActive(id, emargementContext);
				actives.add(active);
				salles.put(active.getId(), surveillantExterneService.salle(active));
			} catch (AccessDeniedException e) {
				// lien révoqué, expiré ou salle clôturée : ignoré
			}
		}
		if (actives.isEmpty()) {
			throw new AccessDeniedException("Aucune invitation active");
		}
		InvitationExterne courante = actives.stream().filter(i -> i.getId().equals(invitation)).findFirst()
				.orElse(actives.get(0));
		SessionLocation sl = salles.get(courante.getId());
		boolean ouvert = surveillantExterneService.isOuvert(sl);
		boolean trombiPossible = Boolean.TRUE.equals(appliConfigService.isTrombiViewEnabled());
		model.addAttribute("active", "externe");
		model.addAttribute("contextKey", emargementContext);
		model.addAttribute("actives", actives);
		model.addAttribute("salles", salles);
		model.addAttribute("courante", courante);
		model.addAttribute("sessionLocation", sl);
		model.addAttribute("sessionEpreuve", sl.getSessionEpreuve());
		model.addAttribute("ouvert", ouvert);
		model.addAttribute("trombiPossible", trombiPossible);
		model.addAttribute("trombi", trombiPossible && "trombi".equals(vue));
		model.addAttribute("scanPossible", ouvert
				&& (Boolean.TRUE.equals(appliConfigService.isUserQrCodeEnabled())
						|| Boolean.TRUE.equals(appliConfigService.isCardQrCodeEnabled())));
		model.addAttribute("motifs", surveillantExterneService.motifs());
		model.addAttribute("qrSessionPossible", surveillantExterneService.isQrCodeSessionPossible(sl));
		if (ouvert) {
			List<TagCheck> tagChecks = surveillantExterneService.inscrits(sl);
			boolean second = Boolean.TRUE.equals(sl.getSessionEpreuve().getIsSecondTag());
			model.addAttribute("tagChecks", tagChecks);
			model.addAttribute("nbPresents", tagChecks.stream()
					.filter(tc -> (second ? tc.getTagDate2() : tc.getTagDate()) != null).count());
		}
		return "externe/presence";
	}

	@PostMapping("/presence/{tagCheckId}")
	public String pointer(@PathVariable String emargementContext, @PathVariable Long tagCheckId,
			@RequestParam Long invitation, @RequestParam boolean present,
			@RequestParam(required = false) Integer tag, @AuthenticationPrincipal ExterneUserDetails user, RedirectAttributes redirectAttributes) {
		InvitationExterne active = ouverte(user, emargementContext, invitation);
		try {
			if (!surveillantExterneService.pointer(active, tagCheckId, present, tag)) {
				redirectAttributes.addFlashAttribute("erreur",
						"Cette personne figure sur la liste d'exclusion : prévenez le gestionnaire.");
			}
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("erreur", e.getMessage());
		}
		return retour(emargementContext, invitation, tagCheckId);
	}

	@PostMapping("/commentaire/{tagCheckId}")
	public String commenter(@PathVariable String emargementContext, @PathVariable Long tagCheckId,
			@RequestParam Long invitation, @RequestParam(required = false) String comment,
			@AuthenticationPrincipal ExterneUserDetails user) {
		surveillantExterneService.commenter(ouverte(user, emargementContext, invitation), tagCheckId, comment);
		return retour(emargementContext, invitation, tagCheckId);
	}

	@PostMapping("/absence/{tagCheckId}")
	public String absence(@PathVariable String emargementContext, @PathVariable Long tagCheckId,
			@RequestParam Long invitation, @RequestParam Long motifAbsence,
			@RequestParam(required = false) String comment, @AuthenticationPrincipal ExterneUserDetails user,
			RedirectAttributes redirectAttributes) throws IOException {
		try {
			surveillantExterneService.declarerAbsence(ouverte(user, emargementContext, invitation), tagCheckId,
					motifAbsence, comment);
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("erreur", e.getMessage());
		}
		return retour(emargementContext, invitation, tagCheckId);
	}

	@PostMapping("/absence/{tagCheckId}/annuler")
	public String annulerAbsence(@PathVariable String emargementContext, @PathVariable Long tagCheckId,
			@RequestParam Long invitation, @AuthenticationPrincipal ExterneUserDetails user) {
		surveillantExterneService.annulerAbsence(ouverte(user, emargementContext, invitation), tagCheckId);
		return retour(emargementContext, invitation, tagCheckId);
	}

	@GetMapping("/photo/{tagCheckId}")
	@ResponseBody
	public ResponseEntity<byte[]> photo(@PathVariable String emargementContext, @PathVariable Long tagCheckId,
			@RequestParam Long invitation, @AuthenticationPrincipal ExterneUserDetails user) {
		byte[] photo = surveillantExterneService.photo(ouverte(user, emargementContext, invitation), tagCheckId);
		return ResponseEntity.ok().cacheControl(CacheControl.maxAge(10, TimeUnit.MINUTES).cachePrivate())
				.body(photo);
	}

	/** Page de projection, ouverte dans un autre onglet. */
	@GetMapping("/qrCodePage")
	public String qrCodePage(@PathVariable String emargementContext, @RequestParam Long invitation,
			@AuthenticationPrincipal ExterneUserDetails user, Model model) {
		InvitationExterne active = ouverte(user, emargementContext, invitation);
		SessionLocation sl = surveillantExterneService.salle(active);
		if (!surveillantExterneService.isQrCodeSessionPossible(sl)) {
			throw new AccessDeniedException("QR code de session non disponible");
		}
		model.addAttribute("active", "externe");
		model.addAttribute("contextKey", emargementContext);
		model.addAttribute("courante", active);
		model.addAttribute("sessionLocation", sl);
		model.addAttribute("sessionEpreuve", sl.getSessionEpreuve());
		model.addAttribute("qrcodeChange", intervalleQrCode());
		return "externe/qrCode";
	}

	@PostMapping("/doubleBadgeage")
	public String doubleBadgeage(@PathVariable String emargementContext, @RequestParam Long invitation,
			@AuthenticationPrincipal ExterneUserDetails user) {
		surveillantExterneService.basculerDoubleBadgeage(ouverte(user, emargementContext, invitation));
		return "redirect:/" + emargementContext + "/externe/presence?invitation=" + invitation;
	}

	@PostMapping("/ajout")
	public String ajouter(@PathVariable String emargementContext, @RequestParam Long invitation,
			@RequestParam String eppn, @AuthenticationPrincipal ExterneUserDetails user,
			RedirectAttributes redirectAttributes) {
		String message = surveillantExterneService.ajouterSessionLibre(ouverte(user, emargementContext, invitation),
				eppn);
		redirectAttributes.addFlashAttribute(message.startsWith("Personne ajoutée") ? "message" : "erreur", message);
		return "redirect:/" + emargementContext + "/externe/presence?invitation=" + invitation;
	}

	/** Empreinte de l'état de la salle, interrogée régulièrement par la page. */
	@GetMapping("/etat")
	@ResponseBody
	public ResponseEntity<String> etat(@PathVariable String emargementContext, @RequestParam Long invitation,
			@AuthenticationPrincipal ExterneUserDetails user) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(surveillantExterneService.empreinte(ouverte(user, emargementContext, invitation)));
	}

	/** QR code de session à afficher (SVG en base64), rafraîchi par la page. */
	@GetMapping("/qrCode")
	@ResponseBody
	public String qrCode(@PathVariable String emargementContext, @RequestParam Long invitation,
			@AuthenticationPrincipal ExterneUserDetails user) {
		return surveillantExterneService.qrCodeSession(ouverte(user, emargementContext, invitation));
	}

	private int intervalleQrCode() {
		try {
			return Integer.parseInt(appliConfigService.getQrCodeChange().trim()) * 1000;
		} catch (NumberFormatException e) {
			return 5000;
		}
	}

	/** Un scan à la fois, sans recharger la page : la réponse est un message à afficher. */
	@PostMapping("/scan")
	@ResponseBody
	public Map<String, String> scan(@PathVariable String emargementContext, @RequestParam Long invitation,
			@RequestParam String value, @AuthenticationPrincipal ExterneUserDetails user) {
		String message = surveillantExterneService.scanner(ouverte(user, emargementContext, invitation), value);
		return Collections.singletonMap("message", message);
	}

	/** Feuille d'émargement de la salle de l'invitation, et d'elle seule. */
	@GetMapping("/pdf")
	public void pdf(@PathVariable String emargementContext, @RequestParam Long invitation,
			@AuthenticationPrincipal ExterneUserDetails user, HttpServletResponse response)
			throws IOException, DocumentException {
		InvitationExterne active = ouverte(user, emargementContext, invitation);
		SessionLocation sl = surveillantExterneService.salle(active);
		if (!surveillantExterneService.isOuvert(sl)) {
			throw new AccessDeniedException("Liste non disponible avant le jour de l'épreuve");
		}
		SessionEpreuve se = sl.getSessionEpreuve();
		List<TagCheck> list = surveillantExterneService.inscrits(sl);
		Document document = new Document();
		response.setContentType("application/pdf");
		response.setHeader("Content-Disposition", tagCheckService.buildContentDisposition(
				"Emargement_" + sl.getLocation().getNom().replaceAll("[^A-Za-z0-9]", "_") + ".pdf"));
		PdfWriter writer = PdfWriter.getInstance(document, response.getOutputStream());
		tagCheckService.getTagCheckListAsPDF(list, document, writer, se, emargementContext, sl.getId());
		if (document.isOpen()) {
			document.close();
		}
	}

	/** Invitation ouverte dans cette session et toujours valide. */
	private InvitationExterne ouverte(ExterneUserDetails user, String emargementContext, Long invitation) {
		if (!user.getInvitationIds().contains(invitation)) {
			throw new AccessDeniedException("Invitation non ouverte dans cette session");
		}
		return surveillantExterneService.invitationActive(invitation, emargementContext);
	}

	private String retour(String emargementContext, Long invitation, Long tagCheckId) {
		return "redirect:/" + emargementContext + "/externe/presence?invitation=" + invitation + "#tc" + tagCheckId;
	}
}
