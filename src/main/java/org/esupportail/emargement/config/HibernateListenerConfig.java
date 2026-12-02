package org.esupportail.emargement.config;

import javax.annotation.PostConstruct;
import javax.persistence.EntityManagerFactory;

import org.esupportail.emargement.listeners.TagTransfertSyncListener;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.EventType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HibernateListenerConfig {

	@Autowired
	EntityManagerFactory entityManagerFactory;

	@Autowired
	TagTransfertSyncListener tagTransfertSyncListener;

	@PostConstruct
	public void registerListeners() {
		SessionFactoryImplementor sessionFactory = entityManagerFactory.unwrap(SessionFactoryImplementor.class);
		EventListenerRegistry registry = sessionFactory.getServiceRegistry().getService(EventListenerRegistry.class);
		registry.appendListeners(EventType.POST_UPDATE, tagTransfertSyncListener);
	}
}
