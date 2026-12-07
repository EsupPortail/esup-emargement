package org.esupportail.emargement.config;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.esupportail.emargement.services.StatConnexionService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class CustomAuthenticationSuccessHandler implements AuthenticationSuccessHandler {
    private final SessionRegistry sessionRegistry;

    public CustomAuthenticationSuccessHandler(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        sessionRegistry.registerNewSession(request.getSession().getId(), authentication.getPrincipal());
        // demande au navigateur d'envoyer la vraie version d'OS (Client Hints) dès la requête suivante
        response.setHeader("Accept-CH", StatConnexionService.ACCEPT_CH);
        response.sendRedirect(request.getContextPath() + "/");
    }
}
