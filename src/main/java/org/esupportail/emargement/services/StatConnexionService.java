package org.esupportail.emargement.services;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import org.esupportail.emargement.domain.StatConnexion;
import org.esupportail.emargement.repositories.StatConnexionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import nl.basjes.parse.useragent.UserAgent;
import nl.basjes.parse.useragent.UserAgentAnalyzer;

/**
 * Statistiques de connexion anonymes des étudiants (rôle USER) : navigateur, système d'exploitation et
 * type d'appareil, par contexte. Seuls des compteurs agrégés par jour sont stockés.
 */
@Service
public class StatConnexionService {

	public static final String INCONNU = "Inconnu";

	/** Version non significative (ex. macOS dont la version est figée dans le User-Agent). */
	public static final String SANS_VERSION = "-";

	/** Les valeurs sous ce seuil (en %) sont regroupées dans « Autres » dans les graphiques. */
	private static final double SEUIL_AUTRES_POURCENT = 3.0;

	public static final String ORDINATEUR = "Ordinateur";
	public static final String IPHONE = "iPhone";
	public static final String IPAD = "iPad";
	public static final String ANDROID_TEL = "Android (téléphone)";
	public static final String ANDROID_TAB = "Android (tablette)";
	public static final String AUTRE = "Autre";

	/** En-têtes utiles à l'analyse (User-Agent + indices envoyés par défaut par Chrome/Edge). */
	private static final List<String> HEADERS = Arrays.asList("User-Agent", "Sec-CH-UA", "Sec-CH-UA-Mobile",
			"Sec-CH-UA-Platform", "Sec-CH-UA-Platform-Version");

	/**
	 * Valeur de l'en-tête de réponse Accept-CH : demande la vraie version d'Android et de Windows
	 * (figée dans le User-Agent de Chrome/Edge).
	 */
	public static final String ACCEPT_CH = "Sec-CH-UA-Platform-Version";

	private static final int RETENTION_ANNEES = 3;

	private final Logger log = LoggerFactory.getLogger(getClass());

	@Value("${emargement.stats.connexion.enabled:true}")
	private boolean enabled;

	/** Contextes ignorés (ex. contextes de test / recette), séparés par des virgules. */
	@Value("${emargement.stats.connexion.exclude-contexts:}")
	private String excludeContexts;

	private final Set<String> contextsExclus = new HashSet<>();

	@Resource
	StatConnexionRepository statConnexionRepository;

	private UserAgentAnalyzer analyzer;

	@PostConstruct
	public void init() {
		for (String c : excludeContexts.split(",")) {
			if (!c.trim().isEmpty()) {
				contextsExclus.add(c.trim());
			}
		}
		if (enabled) {
			// L'initialisation est coûteuse (quelques secondes) : une seule instance, champs limités.
			analyzer = UserAgentAnalyzer.newBuilder().hideMatcherLoadStats().withCache(5000)
					.withField("AgentName").withField("AgentVersionMajor")
					.withField("OperatingSystemName").withField("OperatingSystemVersionMajor")
					.withField("DeviceClass").build();
		}
	}

	public boolean isEnabled() {
		return enabled;
	}

	public boolean isContextExclu(String context) {
		return contextsExclus.contains(context);
	}

	/** Copie les seuls en-têtes utiles (appelé dans le thread de la requête). */
	public Map<String, String> extraireEntetes(HttpServletRequest request) {
		Map<String, String> headers = new HashMap<>();
		for (String name : HEADERS) {
			String v = request.getHeader(name);
			if (v != null) {
				headers.put(name, v);
			}
		}
		return headers;
	}

	/**
	 * @param headers en-têtes déjà copiés depuis la requête (la requête n'est plus valide hors du thread appelant)
	 */
	@Async
	public void enregistrer(Map<String, String> headers, String context) {
		if (!enabled || analyzer == null || headers == null || headers.get("User-Agent") == null
				|| context == null || context.isEmpty()) {
			return;
		}
		try {
			UserAgent ua = analyzer.parse(headers);
			String browser = valeur(ua.getValue("AgentName"), 80);
			String browserMajor = valeur(ua.getValue("AgentVersionMajor"), 20);
			String os = valeur(ua.getValue("OperatingSystemName"), 80);
			String osMajor = os.toLowerCase(Locale.ROOT).startsWith("mac") ? SANS_VERSION
					: valeur(ua.getValue("OperatingSystemVersionMajor"), 20);
			String deviceType = typeAppareil(ua.getValue("DeviceClass"), ua.getValue("OperatingSystemName"));
			LocalDate jour = LocalDate.now();

			if (statConnexionRepository.incrementer(jour, context, browser, browserMajor, os, osMajor, deviceType) == 0) {
				StatConnexion s = new StatConnexion();
				s.setJour(jour);
				s.setContext(context);
				s.setBrowser(browser);
				s.setBrowserMajor(browserMajor);
				s.setOs(os);
				s.setOsMajor(osMajor);
				s.setDeviceType(deviceType);
				try {
					statConnexionRepository.saveAndFlush(s);
				} catch (DataIntegrityViolationException e) {
					// une connexion identique a été insérée en parallèle : on incrémente simplement
					statConnexionRepository.incrementer(jour, context, browser, browserMajor, os, osMajor, deviceType);
				}
			}
		} catch (Exception e) {
			// ne jamais perturber la connexion de l'utilisateur à cause des statistiques
			log.warn("Impossible d'enregistrer la statistique de connexion", e);
		}
	}

	/**
	 * Regroupe la classe d'appareil Yauaa (Desktop, Phone, Mobile, Tablet...) et l'OS en catégories lisibles.
	 * Note : un iPad dont Safari demande le « site pour ordinateur » (réglage par défaut) se présente comme un Mac
	 * et sera compté dans « Ordinateur ».
	 */
	static String typeAppareil(String deviceClass, String osName) {
		String c = deviceClass == null ? "" : deviceClass.toLowerCase(Locale.ROOT);
		String os = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
		boolean tablette = c.equals("tablet");
		boolean mobile = c.equals("phone") || c.equals("mobile");
		if (c.equals("desktop")) {
			return ORDINATEUR;
		}
		if ((mobile || tablette) && (os.contains("ios") || os.contains("ipad") || os.contains("iphone"))) {
			return tablette ? IPAD : IPHONE;
		}
		if ((mobile || tablette) && os.contains("android")) {
			return tablette ? ANDROID_TAB : ANDROID_TEL;
		}
		return AUTRE;
	}

	private String valeur(String v, int max) {
		if (v == null || v.trim().isEmpty() || "Unknown".equalsIgnoreCase(v) || "??".equals(v)) {
			return INCONNU;
		}
		v = v.trim();
		return v.length() > max ? v.substring(0, max) : v;
	}

	/* ---- Lecture pour les graphiques ---- */

	/** Motif "like" (escape '!') : tous les contextes si aucun n'est précisé, sinon la clé exacte. */
	private String motif(String context) {
		if (context == null || context.isEmpty() || "all".equals(context)) {
			return "%";
		}
		return context.replace("!", "!!").replace("%", "!%").replace("_", "!_");
	}

	/** Lignes {libellé "Chrome 120", total}, triées, les petites valeurs étant regroupées dans « Autres ». */
	public List<Object[]> parNavigateur(LocalDate debut, LocalDate fin, String context) {
		return regrouper(statConnexionRepository.countByBrowser(debut, fin, motif(context)));
	}

	public List<Object[]> parOs(LocalDate debut, LocalDate fin, String context) {
		return regrouper(statConnexionRepository.countByOs(debut, fin, motif(context)));
	}

	/** @param rows lignes {nom, version majeure, total} */
	private List<Object[]> regrouper(List<Object[]> rows) {
		Map<String, Long> parLibelle = new LinkedHashMap<>();
		long total = 0;
		for (Object[] r : rows) {
			String nom = String.valueOf(r[0]);
			String version = String.valueOf(r[1]);
			String libelle = (INCONNU.equals(version) || SANS_VERSION.equals(version)) ? nom : nom + " " + version;
			long nb = ((Number) r[2]).longValue();
			parLibelle.merge(libelle, nb, Long::sum);
			total += nb;
		}
		List<Map.Entry<String, Long>> tries = new ArrayList<>(parLibelle.entrySet());
		tries.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
		List<Object[]> resultat = new ArrayList<>();
		long autres = 0;
		for (Map.Entry<String, Long> e : tries) {
			if (total > 0 && e.getValue() * 100.0 / total < SEUIL_AUTRES_POURCENT) {
				autres += e.getValue();
			} else {
				resultat.add(new Object[] { e.getKey(), e.getValue() });
			}
		}
		if (autres > 0) {
			resultat.add(new Object[] { "Autres", autres });
		}
		return resultat;
	}

	public List<Object[]> parTypeAppareil(LocalDate debut, LocalDate fin, String context) {
		return statConnexionRepository.countByDeviceType(debut, fin, motif(context));
	}

	public List<String> getContexts() {
		return statConnexionRepository.findDistinctContexts();
	}

	/** Purge quotidienne des compteurs de plus de RETENTION_ANNEES ans. */
	@Scheduled(cron = "0 30 3 * * *")
	public void purger() {
		if (enabled) {
			statConnexionRepository.purgerAvant(LocalDate.now().minusYears(RETENTION_ANNEES));
		}
	}
}
