package org.esupportail.emargement.services;

import java.util.Set;
import java.util.stream.Collectors;

import org.esupportail.emargement.domain.SessionLocation;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.domain.TagChecker;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import ch.rasc.sse.eventbus.SseEvent;
import ch.rasc.sse.eventbus.SseEventBus;

@Service
public class DataEmitterService {

	private final ApplicationEventPublisher eventPublisher;
	private final SseEventBus eventBus;

	public DataEmitterService(ApplicationEventPublisher eventPublisher, SseEventBus eventBus) {
	    this.eventPublisher = eventPublisher;
	    this.eventBus = eventBus;
	}

	//@Scheduled(initialDelay = 2000, fixedRate = 5_000)
	public void sendData(TagCheck tc, float percent, Long totalPresent, SessionLocation sl, String customMsg) {
		this.eventPublisher.publishEvent(SseEvent.of("tc", tc));
		if(sl !=null) {
			this.eventPublisher.publishEvent(SseEvent.of("sl", sl));
		}
		String suffixe = (tc.getSessionLocationExpected()!=null )? tc.getSessionLocationExpected().getId().toString().concat("@@") : "";
		this.eventPublisher.publishEvent(SseEvent.ofData(suffixe.concat(String.valueOf(percent))));
		this.eventPublisher.publishEvent(SseEvent.of("total", suffixe.concat(String.valueOf(totalPresent))));
		this.eventPublisher.publishEvent(SseEvent.of("customMsg", customMsg));
	}
	
	public void sendDataImport(String nbImportSession, String emargementContext) {
	    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
	    // Utilisateur connu : lui seul. Sinon (cron) : tout le contexte.
	    String prefix = emargementContext + "|" + (auth != null ? auth.getName() + "|" : "");

	    Set<String> clientIds = eventBus.getAllClientIds().stream()
	            .filter(clientId -> clientId.startsWith(prefix))
	            .collect(Collectors.toSet());

	    // Indispensable : une liste de destinataires vide signifie "envoyer à tout le monde"
	    if (clientIds.isEmpty()) {
	        return;
	    }

	    this.eventPublisher.publishEvent(SseEvent.builder()
	            .event("nbImportSession")
	            .data(nbImportSession)
	            .addAllClientIds(clientIds)
	            .build());
	}
	
	public void sendTagChecker(TagChecker tagChecker) {
		this.eventPublisher.publishEvent(SseEvent.of("tagChecker", tagChecker));
	}

}