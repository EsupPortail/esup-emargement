package org.esupportail.emargement.security;

import java.io.IOException;
import java.util.regex.Pattern;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Liste blanche pour les surveillants externes : leur page, la déconnexion et
 * les ressources statiques. Tout le reste est refusé (403), y compris les URL
 * sans règle dans SecurityConfig ; une navigation GET dans le navigateur est
 * simplement ramenée à leur page.
 */
public class ExterneRestrictionFilter extends OncePerRequestFilter {

	private static final Pattern AUTORISE = Pattern.compile(
			"/[^/]+/externe(/.*)?|/logout(/.*)?|/mvnpm/.*|/webjars/.*|/resources/.*|/favicon\\.ico");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth != null && auth.getPrincipal() instanceof ExterneUserDetails
				&& !AUTORISE.matcher(request.getServletPath()).matches()) {
			String accept = request.getHeader("Accept");
			if ("GET".equals(request.getMethod()) && accept != null && accept.contains("text/html")) {
				// Navigation dans le navigateur (ex. la racine du site) : retour à sa page
				String contextKey = ((ExterneUserDetails) auth.getPrincipal()).getContextAuthorities().keySet()
						.iterator().next();
				response.sendRedirect(request.getContextPath() + "/" + contextKey + "/externe/presence");
			} else {
				response.sendError(HttpServletResponse.SC_FORBIDDEN);
			}
			return;
		}
		chain.doFilter(request, response);
	}
}
