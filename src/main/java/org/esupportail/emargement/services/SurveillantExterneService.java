package org.esupportail.emargement.services;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.esupportail.emargement.domain.Absence;
import org.esupportail.emargement.domain.Context;
import org.esupportail.emargement.domain.MotifAbsence;
import org.esupportail.emargement.domain.InvitationExterne;
import org.esupportail.emargement.domain.SessionEpreuve;
import org.esupportail.emargement.domain.SessionLocation;
import org.esupportail.emargement.domain.SurveillantExterne;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.domain.TagCheck.TypeEmargement;
import org.esupportail.emargement.domain.TagChecker;
import org.esupportail.emargement.domain.UserApp;
import org.esupportail.emargement.repositories.AbsenceRepository;
import org.esupportail.emargement.repositories.AppliConfigRepository;
import org.esupportail.emargement.repositories.ContextRepository;
import org.esupportail.emargement.repositories.MotifAbsenceRepository;
import org.esupportail.emargement.repositories.StoredFileRepository;
import org.esupportail.emargement.utils.QrCodeSigner;
import org.esupportail.emargement.utils.ToolUtil;
import org.esupportail.emargement.repositories.InvitationExterneRepository;
import org.esupportail.emargement.repositories.SessionLocationRepository;
import org.esupportail.emargement.repositories.SurveillantExterneRepository;
import org.esupportail.emargement.repositories.TagCheckRepository;
import org.esupportail.emargement.repositories.TagCheckerRepository;
import org.esupportail.emargement.repositories.UserAppRepository;
import org.esupportail.emargement.utils.AccesExterneUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SurveillantExterneService {

	private final Logger log = LoggerFactory.getLogger(getClass());

	@Autowired
	SurveillantExterneRepository surveillantExterneRepository;

	@Autowired
	InvitationExterneRepository invitationExterneRepository;

	@Autowired
	SessionLocationRepository sessionLocationRepository;

	@Autowired
	org.esupportail.emargement.repositories.SessionEpreuveRepository sessionEpreuveRepository;

	@Autowired
	TagCheckerRepository tagCheckerRepository;

	@Autowired
	TagCheckRepository tagCheckRepository;

	@Autowired
	UserAppRepository userAppRepository;

	@Autowired
	ContextRepository contextRepository;

	@Autowired
	SessionEpreuveService sessionEpreuveService;

	@Autowired
	TagCheckService tagCheckService;

	@Autowired
	GroupeService groupeService;

	@Autowired
	DataEmitterService dataEmitterService;

	@Autowired
	EmailService emailService;

	@Autowired
	AppliConfigService appliConfigService;

	@Autowired
	LdapService ldapService;

	@Autowired
	AbsenceService absenceService;

	@Autowired
	AbsenceRepository absenceRepository;

	@Autowired
	StoredFileRepository storedFileRepository;

	@Autowired
	MotifAbsenceRepository motifAbsenceRepository;

	@Autowired
	AppliConfigRepository appliConfigRepository;

	@Autowired
	PhotoService photoService;

	@Autowired
	PresenceService presenceService;

	@Autowired
	ToolUtil toolUtil;

	@Autowired
	QrCodeSigner qrCodeSigner;

	@Value("${app.url}")
	private String appUrl;

	/** Résultat d'une invitation : le lien n'est rendu que si aucun mail n'est parti. */
	public static class Envoi {
		private final boolean mailEnvoye;
		private final String lien;

		Envoi(boolean mailEnvoye, String lien) {
			this.mailEnvoye = mailEnvoye;
			this.lien = lien;
		}

		public boolean isMailEnvoye() {
			return mailEnvoye;
		}

		public String getLien() {
			return lien;
		}
	}

	/** Invite une personne, en la réutilisant si son adresse est déjà connue. */
	@Transactional
	public Envoi inviter(String contextKey, String nom, String prenom, String email, Long sessionLocationId) {
		Context context = contextRepository.findByContextKey(contextKey);
		verifierActive(context);
		String adresse = email.trim().toLowerCase();
		SurveillantExterne surveillant = surveillantExterneRepository
				.findFirstByContextIdAndEmail(context.getId(), adresse);
		if (surveillant == null) {
			surveillant = new SurveillantExterne();
			surveillant.setContextId(context.getId());
			surveillant.setEmail(adresse);
			surveillant.setEppn(SurveillantExterne.PREFIXE + UUID.randomUUID());
			surveillant.setDateCreation(new Date());
		} else if (surveillant.isRattache()) {
			throw new IllegalStateException("Cette personne a un compte : affectez-la comme un surveillant habituel");
		}
		surveillant.setNom(nom.trim());
		surveillant.setPrenom(prenom.trim());
		surveillantExterneRepository.save(surveillant);
		return creerInvitation(context, surveillant, salle(context.getId(), sessionLocationId));
	}

	/** Nouveau lien pour la même salle ; l'ancien ne fonctionne plus. */
	@Transactional
	public Envoi renvoyer(String contextKey, Long invitationId) {
		Context context = contextRepository.findByContextKey(contextKey);
		verifierActive(context);
		InvitationExterne ancienne = invitation(context, invitationId);
		if (ancienne.getSurveillant().isRattache()) {
			throw new IllegalStateException("Cette personne a désormais un compte");
		}
		return creerInvitation(context, ancienne.getSurveillant(),
				salle(context.getId(), ancienne.getSessionLocationId()));
	}

	@Transactional
	public void revoquer(String contextKey, Long invitationId) {
		InvitationExterne invitation = invitation(contextRepository.findByContextKey(contextKey), invitationId);
		revoquer(invitation);
	}

	/**
	 * Supprime la personne, ses liens et, si elle n'a pas de compte, son compte
	 * technique et ses affectations. Refusé si elle a déjà pointé quelqu'un : on
	 * conserve alors l'historique, les liens pouvant être révoqués.
	 */
	@Transactional
	public void supprimer(String contextKey, Long surveillantId) {
		Context context = contextRepository.findByContextKey(contextKey);
		SurveillantExterne surveillant = surveillantExterneRepository.findById(surveillantId)
				.filter(s -> s.getContextId().equals(context.getId()))
				.orElseThrow(() -> new AccessDeniedException("Surveillant inconnu"));
		if (!surveillant.isRattache()) {
			List<TagChecker> affectations = tagCheckerRepository.findByContextAndUserAppEppn(context,
					surveillant.getEppn());
			List<Long> ids = affectations.stream().map(TagChecker::getId).collect(java.util.stream.Collectors.toList());
			if (!ids.isEmpty() && tagCheckRepository.existsByTagCheckerIdInOrTagChecker2IdIn(ids, ids)) {
				throw new IllegalStateException(
						"Suppression impossible : cette personne a déjà pointé. Révoquez ses liens à la place.");
			}
			tagCheckerRepository.deleteAll(affectations);
			tagCheckerRepository.flush();
			UserApp technique = userAppRepository.findByEppnAndContext(surveillant.getEppn(), context);
			if (technique != null) {
				userAppRepository.delete(technique);
			}
		}
		invitationExterneRepository.deleteAll(invitationExterneRepository.findBySurveillantOrderByDateCreationDesc(surveillant));
		surveillantExterneRepository.delete(surveillant);
	}

	/**
	 * La personne a obtenu un compte : ses affectations passent sur son eppn.
	 */
	@Transactional
	public void rattacherCompte(String contextKey, Long surveillantId, String eppn) {
		Context context = contextRepository.findByContextKey(contextKey);
		SurveillantExterne surveillant = surveillantExterneRepository.findById(surveillantId)
				.filter(s -> s.getContextId().equals(context.getId()))
				.orElseThrow(() -> new AccessDeniedException("Surveillant inconnu"));
		String nouvelEppn = eppn.trim();
		if (surveillant.isRattache() || nouvelEppn.startsWith(SurveillantExterne.PREFIXE)
				|| ldapService.getUsers(nouvelEppn).isEmpty()) {
			throw new IllegalStateException("Compte introuvable ou déjà rattaché");
		}
		UserApp technique = userAppRepository.findByEppnAndContext(surveillant.getEppn(), context);
		UserApp existant = userAppRepository.findByEppnAndContext(nouvelEppn, context);
		if (technique != null && existant != null) {
			List<TagChecker> affectations = tagCheckerRepository.findAll().stream()
					.filter(tc -> tc.getUserApp() != null && tc.getUserApp().getId().equals(technique.getId()))
					.collect(java.util.stream.Collectors.toList());
			affectations.forEach(tc -> tc.setUserApp(existant));
			tagCheckerRepository.saveAll(affectations);
			tagCheckerRepository.flush();
			userAppRepository.delete(technique);
		} else if (technique != null) {
			technique.setEppn(nouvelEppn);
			userAppRepository.save(technique);
		}
		invitationExterneRepository.findBySurveillantOrderByDateCreationDesc(surveillant).forEach(this::revoquer);
		surveillant.setEppn(nouvelEppn);
		surveillantExterneRepository.save(surveillant);
	}

	/** Invitation correspondant au token, si elle permet de se connecter. */
	public InvitationExterne trouverParToken(String token) {
		InvitationExterne invitation = invitationExterneRepository
				.findFirstByTokenHash(AccesExterneUtils.hash(token));
		return (invitation != null && motifRefus(invitation) == null) ? invitation : null;
	}

	/** null si l'accès est permis, sinon la raison du refus. Vérifié à chaque requête. */
	public String motifRefus(InvitationExterne invitation) {
		SurveillantExterne surveillant = invitation.getSurveillant();
		if (!appliConfigService.isSurveillantExterneEnabled(surveillant.getContextId())) {
			return "Cette fonction n'est pas activée.";
		}
		if (invitation.getDateRevocation() != null || surveillant.isRattache()
				|| invitation.getDateExpiration().before(new Date())) {
			return "Ce lien n'est plus valide.";
		}
		SessionLocation sl = sessionLocationRepository.findById(invitation.getSessionLocationId()).orElse(null);
		if (sl == null || !sl.getContext().getId().equals(surveillant.getContextId())
				|| !tagCheckerRepository
						.findFirstByUserAppEppnAndSessionLocationId(surveillant.getEppn(), sl.getId()).isPresent()) {
			return "Vous n'êtes plus affecté à cette salle.";
		}
		if (sessionEpreuveService.isSessionEpreuveClosed(sl.getSessionEpreuve())) {
			return "Cette session est clôturée.";
		}
		return null;
	}

	/** Invitation de l'utilisateur connecté, revérifiée. */
	public InvitationExterne invitationActive(Long invitationId, String contextKey) {
		InvitationExterne invitation = invitationExterneRepository.findById(invitationId)
				.orElseThrow(() -> new AccessDeniedException("Invitation inconnue"));
		Context context = contextRepository.findByContextKey(contextKey);
		if (context == null || !context.getId().equals(invitation.getSurveillant().getContextId())
				|| motifRefus(invitation) != null) {
			throw new AccessDeniedException("Accès refusé");
		}
		return invitation;
	}

	@Transactional
	public void marquerUtilisation(InvitationExterne invitation) {
		if (invitation.getDateUtilisation() == null) {
			invitation.setDateUtilisation(new Date());
			invitationExterneRepository.save(invitation);
		}
	}

	public SessionLocation salle(InvitationExterne invitation) {
		return sessionLocationRepository.findById(invitation.getSessionLocationId()).orElse(null);
	}

	public boolean isOuvert(SessionLocation sl) {
		return !new Date().before(AccesExterneUtils.debut(sl.getSessionEpreuve().getDateExamen()));
	}

	/**
	 * Active ou désactive le double badgeage de la session, comme l'écran
	 * superviseur : le réglage vaut pour toute la session.
	 */
	@Transactional
	public void basculerDoubleBadgeage(InvitationExterne invitation) {
		SessionLocation sl = salle(invitation);
		if (!isOuvert(sl)) {
			throw new AccessDeniedException("Session non ouverte");
		}
		SessionEpreuve se = sl.getSessionEpreuve();
		se.setIsSecondTag(!Boolean.TRUE.equals(se.getIsSecondTag()));
		sessionEpreuveRepository.save(se);
	}

	/**
	 * Empreinte de l'état de la salle (pointages, absences, commentaires, mode) :
	 * la page l'interroge pour savoir s'il faut se rafraîchir. Ne renvoie aucune
	 * donnée personnelle et reste volontairement légère (pas d'appel annuaire).
	 */
	public String empreinte(InvitationExterne invitation) {
		SessionLocation sl = salle(invitation);
		if (!isOuvert(sl)) {
			return "ferme";
		}
		StringBuilder sb = new StringBuilder();
		sb.append(sl.getSessionEpreuve().getIsSecondTag());
		for (TagCheck tc : tagCheckRepository.findTagCheckBySessionLocationExpectedId(sl.getId())) {
			sb.append('|').append(tc.getId()).append(':').append(tc.getTagDate() == null ? 0 : tc.getTagDate().getTime())
					.append(':').append(tc.getTagDate2() == null ? 0 : tc.getTagDate2().getTime()).append(':')
					.append(tc.getAbsence() == null ? 0 : tc.getAbsence().getId()).append(':')
					.append(tc.getComment() == null ? 0 : tc.getComment().hashCode());
		}
		return Integer.toHexString(sb.toString().hashCode());
	}

	public List<TagCheck> inscrits(SessionLocation sl) {
		List<TagCheck> list = new ArrayList<>(tagCheckRepository.findTagCheckBySessionLocationExpectedId(sl.getId()));
		tagCheckService.setNomPrenomTagChecks(list, false, false, false);
		list.sort((a, b) -> String.valueOf(a.getNomPrenom()).compareToIgnoreCase(String.valueOf(b.getNomPrenom())));
		return list;
	}

	/**
	 * Pointage d'un inscrit de la salle de l'invitation, et d'elle seule.
	 *
	 * @return false si la personne est sur la liste d'exclusion
	 */
	@Transactional
	public boolean pointer(InvitationExterne invitation, Long tagCheckId, boolean present) {
		return pointer(invitation, tagCheckId, present, TypeEmargement.MANUAL, null);
	}

	/** tag : 1 ou 2 pour viser un badgeage précis (double badgeage) ; null = suivre le mode de la session. */
	@Transactional
	public boolean pointer(InvitationExterne invitation, Long tagCheckId, boolean present, Integer tag) {
		return pointer(invitation, tagCheckId, present, TypeEmargement.MANUAL, tag);
	}

	@Transactional
	public boolean pointer(InvitationExterne invitation, Long tagCheckId, boolean present, TypeEmargement type) {
		return pointer(invitation, tagCheckId, present, type, null);
	}

	@Transactional
	public boolean pointer(InvitationExterne invitation, Long tagCheckId, boolean present, TypeEmargement type,
			Integer tag) {
		SessionLocation sl = salle(invitation);
		SessionEpreuve se = sl.getSessionEpreuve();
		TagCheck tc = inscrit(invitation, tagCheckId);
		if (present && tc.getAbsence() != null) {
			throw new IllegalStateException("Une absence est déclarée : annulez-la avant de pointer");
		}
		String eppn = tc.getPerson() != null ? tc.getPerson().getEppn() : tc.getGuest().getEmail();
		if (present && groupeService.isBlackListed(se.getBlackListGroupe(), eppn)) {
			return false;
		}
		TagChecker tagChecker = tagCheckerRepository
				.findFirstByUserAppEppnAndSessionLocationId(invitation.getSurveillant().getEppn(), sl.getId())
				.orElseThrow(() -> new AccessDeniedException("Affectation introuvable"));
		boolean double_ = Boolean.TRUE.equals(se.getIsSecondTag());
		boolean second = double_ && (tag == null || tag == 2);
		tc.setSessionEpreuve(se);
		if (second) {
			tc.setTypeEmargement2(present ? type : null);
			tc.setTagChecker2(tagChecker);
		} else {
			tc.setTypeEmargement(present ? type : null);
			tc.setTagChecker(tagChecker);
		}
		tc.setNbBadgeage(present ? nbBadgeage(tc, second, type) : null);
		Date date = present ? new Date() : null;
		if (second) {
			tc.setTagDate2(date);
		} else {
			tc.setTagDate(date);
		}
		if (!present) {
			tc.setProxyPerson(null);
		}
		tc.setSessionLocationBadged(present ? sl : null);
		tagCheckRepository.saveAndFlush(tc);
		notifier(tc, sl);
		return true;
	}

	/**
	 * Même règle que TagCheckService.getNbBadgeage, mais pour le badgeage visé
	 * (1 ou 2) : cette méthode suit le mode de la session et échoue quand on vise
	 * l'autre badgeage.
	 */
	private int nbBadgeage(TagCheck tc, boolean second, TypeEmargement type) {
		int precedent = tc.getNbBadgeage() == null ? 0 : tc.getNbBadgeage();
		Date dateActuelle = second ? tc.getTagDate2() : tc.getTagDate();
		if (type.name().startsWith(TypeEmargement.QRCODE.name())) {
			if (dateActuelle == null) {
				return precedent + 1;
			}
			long secondes = java.time.temporal.ChronoUnit.SECONDS.between(dateActuelle.toInstant(),
					new Date().toInstant());
			return secondes > 60 ? precedent + 1 : 0;
		}
		return precedent + 1;
	}

	/** Met à jour les écrans des surveillants internes, comme le pointage habituel. */
	private void notifier(TagCheck tc, SessionLocation sl) {
		tagCheckService.setNomPrenomTagChecks(java.util.Collections.singletonList(tc), false, false, false);
		long attendus = tagCheckRepository.countBySessionLocationExpectedId(sl.getId());
		long presents = tagCheckRepository.countBySessionLocationExpectedIdAndTagDateIsNotNull(sl.getId());
		sl.setNbPresentsSessionLocation(presents);
		float percent = attendus == 0 ? 0 : 100f * presents / attendus;
		dataEmitterService.sendData(tc, percent, presents, sl, "");
	}

	public boolean isQrCodeSessionPossible(SessionLocation sl) {
		return isOuvert(sl) && Boolean.TRUE.equals(appliConfigService.isSessionQrCodeEnabled());
	}

	/**
	 * QR code de session de la salle, signé et daté comme celui de l'écran
	 * surveillant ; l'externe y figure comme surveillant de la salle.
	 * Retourne le SVG encodé en base64.
	 */
	public String qrCodeSession(InvitationExterne invitation) {
		SessionLocation sl = salle(invitation);
		if (!isQrCodeSessionPossible(sl)) {
			throw new AccessDeniedException("QR code de session non disponible");
		}
		String contenu = "true,dummy," + sl.getId() + ",dummy,qrcode@@@" + System.currentTimeMillis() / 1000 + "@@@"
				+ sl.getContext().getId() + "@@@" + invitation.getSurveillant().getEppn();
		String url = appUrl + "/" + sl.getContext().getKey() + "/user?scanClass=show&value=";
		try {
			return toolUtil.encodeToBase64(toolUtil.generateQRCodeSvg(
					url + "qrcodeSession" + qrCodeSigner.sign(toolUtil.encodeToBase64(contenu))));
		} catch (com.google.zxing.WriterException e) {
			throw new IllegalStateException("Génération du QR code impossible", e);
		}
	}

	/**
	 * Ajout d'une personne par son eppn, réservé aux sessions libres. Les messages
	 * d'échec restent génériques : l'externe ne peut pas sonder l'annuaire.
	 * Sans transaction englobante, comme le scan.
	 */
	public String ajouterSessionLibre(InvitationExterne invitation, String saisie) {
		SessionLocation sl = salle(invitation);
		SessionEpreuve se = sl.getSessionEpreuve();
		if (!isOuvert(sl) || !Boolean.TRUE.equals(se.getIsSessionLibre())) {
			throw new AccessDeniedException("Ajout non autorisé");
		}
		String eppn = saisie == null ? "" : saisie.trim();
		if (!eppn.matches("[A-Za-z0-9._@-]{3,100}")) {
			return "Eppn invalide.";
		}
		if (!tagCheckRepository.findTagCheckBySessionLocationExpectedIdAndPersonEppnEquals(sl.getId(), eppn)
				.isEmpty()) {
			return "Cette personne est déjà dans la salle.";
		}
		if (ldapService.getUsers(eppn).isEmpty()
				|| presenceService.saveTagCheckSessionLibre(sl.getId(), eppn, sl.getContext().getKey(), sl)) {
			return "Ajout impossible : vérifiez l'eppn ou prévenez le gestionnaire.";
		}
		if (se.getBlackListGroupe() != null && Boolean.TRUE.equals(se.getIsSaveInExcluded())) {
			groupeService.addMember(eppn, java.util.Collections.singletonList(se.getBlackListGroupe().getId()));
		}
		return "Personne ajoutée à la salle.";
	}

	/** Inscrit de la salle de l'invitation, et d'elle seule. */
	public TagCheck inscrit(InvitationExterne invitation, Long tagCheckId) {
		SessionLocation sl = salle(invitation);
		TagCheck tc = tagCheckRepository.findById(tagCheckId).orElse(null);
		if (!isOuvert(sl) || tc == null || tc.getSessionLocationExpected() == null
				|| !tc.getSessionLocationExpected().getId().equals(sl.getId())) {
			throw new AccessDeniedException("Accès refusé");
		}
		return tc;
	}

	@Transactional
	public void commenter(InvitationExterne invitation, Long tagCheckId, String comment) {
		TagCheck tc = inscrit(invitation, tagCheckId);
		tc.setComment(comment == null || comment.trim().isEmpty() ? null : comment.trim());
		tagCheckRepository.save(tc);
	}

	/** Motifs proposés aux surveillants, comme sur l'écran habituel. */
	public List<MotifAbsence> motifs() {
		return motifAbsenceRepository.findByIsActifTrueAndIsTagCheckerVisibleTrueOrderByLibelle();
	}

	@Transactional
	public void declarerAbsence(InvitationExterne invitation, Long tagCheckId, Long motifId, String comment)
			throws java.io.IOException {
		TagCheck tc = inscrit(invitation, tagCheckId);
		MotifAbsence motif = motifs().stream().filter(m -> m.getId().equals(motifId)).findFirst()
				.orElseThrow(() -> new AccessDeniedException("Motif non autorisé"));
		if (tc.getPerson() == null || tc.getTagDate() != null || tc.getTagDate2() != null) {
			throw new IllegalStateException("Cette personne est pointée présente : annulez d'abord le pointage");
		}
		Absence absence = absenceService.createAbsence(tc, new Absence());
		absence.setCommentaire(comment);
		absence.setMotifAbsence(motif);
		tc.setAbsence(absence);
		tagCheckRepository.save(tc);
	}

	@Transactional
	public void annulerAbsence(InvitationExterne invitation, Long tagCheckId) {
		TagCheck tc = inscrit(invitation, tagCheckId);
		Absence absence = tc.getAbsence();
		if (absence == null) {
			return;
		}
		tc.setAbsence(null);
		tagCheckRepository.save(tc);
		if (tagCheckRepository.findByAbsence(absence).isEmpty()) {
			storedFileRepository.deleteAll(storedFileRepository.findByAbsence(absence));
			absenceRepository.delete(absence);
		}
	}

	public byte[] photo(InvitationExterne invitation, Long tagCheckId) {
		TagCheck tc = inscrit(invitation, tagCheckId);
		// Comme sur l'écran superviseur : la photo n'est donnée qu'une fois la personne émargée
		if (tc.getPerson() == null || (tc.getTagDate() == null && tc.getTagDate2() == null)) {
			return photoService.getDefaultPhoto();
		}
		try {
			return photoService.getPhoto(tc.getPerson().getEppn());
		} catch (org.springframework.web.client.RestClientException e) {
			return photoService.getDefaultPhoto();
		}
	}

	/**
	 * Scan du QR code d'un participant ou de sa carte. Rien n'est lu en dehors de
	 * la salle de l'invitation ; la personne n'est jamais ajoutée par le scan.
	 * Sans transaction englobante : un échec d'ajout ne doit pas invalider le reste.
	 */
	public String scanner(InvitationExterne invitation, String value) {
		SessionLocation sl = salle(invitation);
		SessionEpreuve se = sl.getSessionEpreuve();
		if (!isOuvert(sl) || value == null) {
			throw new AccessDeniedException("Scan non autorisé");
		}
		String saisie = value.trim();
		String eppn;
		TypeEmargement type;
		if (saisie.startsWith("qrcodeUser")) {
			if (!Boolean.TRUE.equals(appliConfigService.isUserQrCodeEnabled())) {
				return "Le QR code participant n'est pas activé.";
			}
			try {
				String override = null;
				String presence = saisie;
				if (presence.contains("@@@")) {
					String[] parts = presence.split("@@@");
					presence = parts[0];
					override = toolUtil.decodeFromBase64(parts[1]);
				}
				String[] temp = toolUtil.decodeFromBase64(presence.replace("qrcodeUser", "")).split("@@@");
				if (temp.length < 3 || !sl.getContext().getId().equals(Long.valueOf(temp[2]))) {
					return "QR code invalide.";
				}
				if (!"notime".equals(temp[1])) {
					Long validite = Long.valueOf(appliConfigRepository
							.findFirstByContextAndKey(sl.getContext(), "QRCODE_CHANGE").get().getValue());
					if (System.currentTimeMillis() / 1000 - Long.valueOf(temp[1]) > validite) {
						return "QR code expiré : demandez à la personne de le rafraîchir.";
					}
				}
				eppn = override != null ? override : temp[0].split(",")[1].trim();
			} catch (RuntimeException e) {
				return "QR code invalide.";
			}
			type = TypeEmargement.QRCODE_USER;
		} else if (saisie.matches("[A-Za-z0-9._@-]{3,100}")) {
			if (!Boolean.TRUE.equals(appliConfigService.isCardQrCodeEnabled())) {
				return "Le scan de carte n'est pas activé.";
			}
			eppn = saisie;
			type = TypeEmargement.QRCODE_CARD;
		} else {
			return "Code non reconnu.";
		}
		List<TagCheck> existants = tagCheckRepository
				.findTagCheckBySessionLocationExpectedIdAndPersonEppnEquals(sl.getId(), eppn);
		if (!existants.isEmpty()) {
			TagCheck tc = existants.get(0);
			if (tc.getAbsence() != null) {
				return "Une absence est déclarée pour cette personne.";
			}
			if (!pointer(invitation, tc.getId(), true, type)) {
				return "Cette personne figure sur la liste d'exclusion : prévenez le gestionnaire.";
			}
			return "Présence enregistrée.";
		}
		return "Cette personne n'est pas inscrite dans cette salle.";
	}

	private void verifierActive(Context context) {
		if (!appliConfigService.isSurveillantExterneEnabled(context.getId())) {
			throw new IllegalStateException("La fonction « surveillants externes » n'est pas activée");
		}
	}

	private Envoi creerInvitation(Context context, SurveillantExterne surveillant, SessionLocation sl) {
		SessionEpreuve se = sl.getSessionEpreuve();
		Date expiration = AccesExterneUtils.fin(se.getDateExamen(), se.getDateFin(), se.getFinEpreuve());
		if (expiration.before(new Date())) {
			throw new IllegalStateException("Cette épreuve est terminée");
		}
		affecter(context, surveillant, sl);
		invitationExterneRepository.findBySurveillantOrderByDateCreationDesc(surveillant).stream()
				.filter(i -> i.getSessionLocationId().equals(sl.getId()))
				.forEach(this::revoquer);
		String token = AccesExterneUtils.genererToken();
		InvitationExterne invitation = new InvitationExterne();
		invitation.setSurveillant(surveillant);
		invitation.setSessionLocationId(sl.getId());
		invitation.setTokenHash(AccesExterneUtils.hash(token));
		invitation.setDateCreation(new Date());
		invitation.setDateExpiration(expiration);
		invitationExterneRepository.save(invitation);
		return envoyer(surveillant, sl, appUrl + "/acces-externe/" + token);
	}

	private void affecter(Context context, SurveillantExterne surveillant, SessionLocation sl) {
		UserApp userApp = userAppRepository.findByEppnAndContext(surveillant.getEppn(), context);
		if (userApp == null) {
			userApp = new UserApp();
			userApp.setContext(context);
			userApp.setEppn(surveillant.getEppn());
			userApp.setUserRole(UserApp.Role.SUPERVISOR);
			userApp.setDateCreation(new Date());
			userAppRepository.save(userApp);
		}
		if (!tagCheckerRepository.findFirstByUserAppEppnAndSessionLocationId(surveillant.getEppn(), sl.getId())
				.isPresent()) {
			TagChecker tagChecker = new TagChecker();
			tagChecker.setContext(context);
			tagChecker.setUserApp(userApp);
			tagChecker.setSessionLocation(sl);
			tagCheckerRepository.save(tagChecker);
		}
	}

	private Envoi envoyer(SurveillantExterne surveillant, SessionLocation sl, String lien) {
		if (!appliConfigService.isSendEmails()) {
			return new Envoi(false, lien);
		}
		SessionEpreuve se = sl.getSessionEpreuve();
		String texte = "Bonjour " + surveillant.getPrenom() + ",\n\n"
				+ "Vous êtes invité(e) à surveiller une épreuve.\n\n"
				+ "Session : " + se.getNomSessionEpreuve() + "\n"
				+ "Date : " + new SimpleDateFormat("dd/MM/yyyy").format(se.getDateExamen()) + "\n"
				+ "Salle : " + sl.getLocation().getNom() + "\n\n"
				+ "Le jour de l'épreuve, ouvrez ce lien personnel :\n" + lien + "\n\n"
				+ "Ne le transmettez à personne.";
		try {
			emailService.sendSimpleMessage(surveillant.getEmail(), "Invitation à surveiller une épreuve", texte,
					new String[0]);
			return new Envoi(true, null);
		} catch (MailException e) {
			log.error("Envoi de l'invitation impossible à {}", surveillant.getEmail(), e);
			return new Envoi(false, lien);
		}
	}

	private SessionLocation salle(Long contextId, Long sessionLocationId) {
		return sessionLocationRepository.findById(sessionLocationId)
				.filter(sl -> sl.getContext().getId().equals(contextId))
				.orElseThrow(() -> new AccessDeniedException("Salle inconnue"));
	}

	private InvitationExterne invitation(Context context, Long invitationId) {
		return invitationExterneRepository.findById(invitationId)
				.filter(i -> i.getSurveillant().getContextId().equals(context.getId()))
				.orElseThrow(() -> new AccessDeniedException("Invitation inconnue"));
	}

	private void revoquer(InvitationExterne invitation) {
		if (invitation.getDateRevocation() == null) {
			invitation.setDateRevocation(new Date());
			invitationExterneRepository.save(invitation);
		}
	}
}
