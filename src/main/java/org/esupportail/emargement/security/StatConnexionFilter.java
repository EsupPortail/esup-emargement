package org.esupportail.emargement.security;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.esupportail.emargement.services.StatConnexionService;
import org.esupportail.emargement.web.WebUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Compte une fois par session le navigateur / système / appareil des participants qui ouvrent leur onglet
 * participant ({@code /{contexte}/user}). Ne sont comptés que :
 * <ul>
 * <li>les personnes qui n'ont aucun rôle de gestion (SUPER_ADMIN, ADMIN, SUPER_MANAGER, MANAGER, SUPERVISOR)
 * dans aucun contexte, et qui ont le rôle USER dans le contexte courant ;</li>
 * <li>hors « su » (changement d'utilisateur) et hors contextes exclus (propriété
 * emargement.stats.connexion.exclude-contexts).</li>
 * </ul>
 * Les Client Hints (version d'OS), demandés via Accept-CH dans la réponse de connexion, sont présents à
 * cette requête.
 */
@Component
public class StatConnexionFilter extends OncePerRequestFilter {

	private static final String SESSION_FLAG = "statConnexionEnregistree";

	private static final List<String> ROLES_GESTION = Arrays.asList("ROLE_SUPER_ADMIN", "ROLE_ADMIN",
			"ROLE_SUPER_MANAGER", "ROLE_MANAGER", "ROLE_SUPERVISOR");

	// @Autowired et non @Resource : sous Tomcat externe, @Resource est traité par le conteneur (JNDI) sur les filtres
	@Autowired
	StatConnexionService statConnexionService;

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !statConnexionService.isEnabled() || !"GET".equals(request.getMethod())
				|| !request.getServletPath().endsWith("/user");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		HttpSession session = request.getSession(false);
		if (session != null && session.getAttribute(SESSION_FLAG) == null && !WebUtils.isAnonymous()) {
			String context = WebUtils.getContext(request);
			if (!context.isEmpty() && !"all".equals(context) && ("/" + context + "/user").equals(request.getServletPath())
					&& !statConnexionService.isContextExclu(context) && estParticipantSeulement()) {
				session.setAttribute(SESSION_FLAG, Boolean.TRUE);
				statConnexionService.enregistrer(statConnexionService.extraireEntetes(request), context);
			}
		}
		chain.doFilter(request, response);
	}

	/** USER dans le contexte courant, aucun rôle de gestion ailleurs, et pas de changement d'utilisateur. */
	private boolean estParticipantSeulement() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || !(auth.getPrincipal() instanceof ContextUserDetails) || WebUtils.isSwitchUser()
				|| !WebUtils.isUser()) {
			return false;
		}
		Map<String, Set<GrantedAuthority>> parContext = ((ContextUserDetails) auth.getPrincipal())
				.getContextAuthorities();
		if (parContext != null) {
			for (Set<GrantedAuthority> roles : parContext.values()) {
				for (GrantedAuthority ga : roles) {
					if (ROLES_GESTION.contains(ga.getAuthority())) {
						return false;
					}
				}
			}
		}
		return true;
	}
}
