package org.esupportail.emargement.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Utilisateur connecté par un lien d'invitation. Son seul rôle, ROLE_EXTERNE,
 * n'est accepté par aucune des règles destinées aux comptes CAS. Une même
 * session peut porter plusieurs invitations de la même personne.
 */
public class ExterneUserDetails extends ContextUserDetails {

	private static final long serialVersionUID = 1L;

	public static final String ROLE = "ROLE_EXTERNE";

	private final Set<Long> invitationIds = new LinkedHashSet<>();

	public ExterneUserDetails(String eppn, String displayName, String contextKey, Long contextId, Long invitationId) {
		super(eppn, displayName, authorities(contextKey), Collections.singletonList(contextKey),
				Collections.singletonMap(contextKey, contextId));
		this.invitationIds.add(invitationId);
	}

	private static Map<String, Set<GrantedAuthority>> authorities(String contextKey) {
		Set<GrantedAuthority> roles = Collections.singleton(new SimpleGrantedAuthority(ROLE));
		return Collections.singletonMap(contextKey, roles);
	}

	public synchronized void ajouterInvitation(Long invitationId) {
		invitationIds.add(invitationId);
	}

	/** Invitations ouvertes dans cette session ; leur validité est revérifiée à chaque requête. */
	public synchronized Set<Long> getInvitationIds() {
		return new LinkedHashSet<>(invitationIds);
	}
}
