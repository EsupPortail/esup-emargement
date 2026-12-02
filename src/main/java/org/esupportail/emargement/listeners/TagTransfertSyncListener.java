package org.esupportail.emargement.listeners;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

import org.esupportail.emargement.domain.Absence;
import org.esupportail.emargement.domain.Context;
import org.esupportail.emargement.domain.TagCheck;
import org.esupportail.emargement.services.AppliConfigService;
import org.esupportail.emargement.services.TagTransfertEtudiantSessionService;
import org.hibernate.event.spi.PostUpdateEvent;
import org.hibernate.event.spi.PostUpdateEventListener;
import org.hibernate.persister.entity.EntityPersister;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.tuple.entity.EntityMetamodel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Synchronise les statuts de transfert suite à la modification d'un émargement (TagCheck).
 * Exécution différée post-commit en lot (batch) pour préserver les performances.
 */
@Component
public class TagTransfertSyncListener implements PostUpdateEventListener {

    private static final long serialVersionUID = 1L;
    private final transient Logger log = LoggerFactory.getLogger(getClass());

    // Regroupement immuable publié atomiquement pour garantir la thread-safety
    private volatile EntityIndexes indexes;

    @Autowired
    transient TagTransfertEtudiantSessionService tagTransfertEtudiantSessionService;

    @Autowired
    transient AppliConfigService appliConfigService;

    @Override
    public void onPostUpdate(PostUpdateEvent event) {
        // Try/catch global vital : une erreur technique ici ne doit jamais annuler l'émargement métier
        try {
            if (!(event.getEntity() instanceof TagCheck)) {
                return;
            }

            EntityIndexes localIdx = this.indexes;
            if (localIdx == null) {
                localIdx = new EntityIndexes(event.getPersister().getEntityMetamodel());
                this.indexes = localIdx;
            }

            Object[] state = event.getState();
            Object[] oldState = event.getOldState();
            
            EtatEmargement apres = new EtatEmargement(state[localIdx.tagChecker], state[localIdx.absence]);
            
            // oldState est null si l'entité provient d'un entityManager.merge()
            EtatEmargement avant = oldState == null ? null : new EtatEmargement(oldState[localIdx.tagChecker], oldState[localIdx.absence]);
            
            if (apres.equals(avant)) {
                return;
            }

            ChangementsEmargement changements = getChangements();
            if (changements == null) {
                log.warn("Modification du TagCheck {} hors transaction Spring : statuts non synchronisés", event.getId());
                return;
            }
            
            Long contextId = getId((Context) state[localIdx.context]);
            changements.enregistrer((Long) event.getId(), contextId, avant, apres);

        } catch (Exception e) {
            log.error("Erreur inattendue dans le listener TagTransfertSyncListener pour l'entité {}. "
                    + "La synchronisation est ignorée pour ne pas bloquer l'émargement.", event.getId(), e);
        }
    }

    private ChangementsEmargement getChangements() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return null;
        }
        
        return TransactionSynchronizationManager.getSynchronizations().stream()
                .filter(SynchronisationTransferts.class::isInstance)
                .map(s -> ((SynchronisationTransferts) s).changements)
                .findFirst()
                .orElseGet(() -> {
                    SynchronisationTransferts sync = new SynchronisationTransferts();
                    TransactionSynchronizationManager.registerSynchronization(sync);
                    return sync.changements;
                });
    }

    @Override
    public boolean requiresPostCommitHanding(EntityPersister persister) {
        return false;
    }

    // Extraction de l'ID sans déclencher de requête SQL (LazyLoading)
    private static Long getId(Context context) {
        if (context == null) return null;
        if (context instanceof HibernateProxy) {
            return (Long) ((HibernateProxy) context).getHibernateLazyInitializer().getIdentifier();
        }
        return context.getId();
    }

    /** Hook Spring : déclenché uniquement si la transaction principale a réussi. */
    private class SynchronisationTransferts implements TransactionSynchronization {
        private final ChangementsEmargement changements = new ChangementsEmargement();

        @Override
        public void afterCommit() {
            try {
                // Cache local pour éviter de sur-solliciter l'AppliConfigService
                Map<Long, Boolean> transfertActif = new HashMap<>();
                changements.classer(ctxId -> ctxId != null && transfertActif.computeIfAbsent(ctxId, 
                        id -> Boolean.TRUE.equals(appliConfigService.isTransfertEnabled(id))));

                if (changements.vides.isEmpty() && changements.renseignes.isEmpty() && changements.modifies.isEmpty()) {
                    return;
                }
                
                log.debug("Synchro transferts : {} vidé(s), {} renseigné(s), {} modifié(s)", 
                        changements.vides.size(), changements.renseignes.size(), changements.modifies.size());
                tagTransfertEtudiantSessionService.synchroniserStatuts(changements.vides, changements.renseignes, changements.modifies);
            } catch (Exception e) {
                log.error("Erreur synchro statuts transfert (vidés {}, renseignés {}, modifiés {})", 
                        changements.vides, changements.renseignes, changements.modifies, e);
            }
        }
    }

    private static class EntityIndexes {
        final int tagChecker;
        final int absence;
        final int context;

        EntityIndexes(EntityMetamodel metamodel) {
            this.tagChecker = metamodel.getPropertyIndex("tagChecker");
            this.absence = metamodel.getPropertyIndex("absence");
            this.context = metamodel.getPropertyIndex("context");
        }
    }

    private static final class EtatEmargement {
        private final boolean present;
        private final Long absenceId;

        EtatEmargement(Object tagChecker, Object absence) {
            this.present = (tagChecker != null);
            this.absenceId = getAbsenceId(absence);
        }

        boolean isRenseigne() {
            return present || absenceId != null;
        }

        private static Long getAbsenceId(Object absence) {
            if (absence == null) return null;
            if (absence instanceof HibernateProxy) {
                return (Long) ((HibernateProxy) absence).getHibernateLazyInitializer().getIdentifier();
            }
            return ((Absence) absence).getId();
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof EtatEmargement)) return false;
            EtatEmargement that = (EtatEmargement) o;
            return present == that.present && Objects.equals(absenceId, that.absenceId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(present, absenceId);
        }
    }

    private static final class ChangementsEmargement {
        
        private static class Transition {
            final Long contextId;
            final EtatEmargement avant;
            EtatEmargement apres;

            Transition(Long contextId, EtatEmargement avant, EtatEmargement apres) {
                this.contextId = contextId;
                this.avant = avant;
                this.apres = apres;
            }
        }

        private final Map<Long, Transition> transitions = new HashMap<>();
        private final List<Long> vides = new ArrayList<>();
        private final List<Long> renseignes = new ArrayList<>();
        private final List<Long> modifies = new ArrayList<>();

        void enregistrer(Long tagCheckId, Long contextId, EtatEmargement avant, EtatEmargement apres) {
            // L'état "avant" initial est préservé en cas de multiples flushs de la même entité
            transitions.compute(tagCheckId, (id, t) -> {
                if (t == null) {
                    return new Transition(contextId, avant, apres);
                }
                t.apres = apres; 
                return t;
            });
        }

        void classer(Predicate<Long> transfertActif) {
            for (Map.Entry<Long, Transition> entry : transitions.entrySet()) {
                Long id = entry.getKey();
                Transition t = entry.getValue();

                if (!transfertActif.test(t.contextId) || Objects.equals(t.avant, t.apres)) {
                    continue;
                }

                if (t.avant == null) {
                    (t.apres.isRenseigne() ? renseignes : vides).add(id);
                } else if (t.avant.isRenseigne() && !t.apres.isRenseigne()) {
                    vides.add(id);
                } else if (!t.avant.isRenseigne() && t.apres.isRenseigne()) {
                    renseignes.add(id);
                } else {
                    modifies.add(id);
                }
            }
        }
    }
}