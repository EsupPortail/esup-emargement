package org.esupportail.emargement.config;

import java.util.ArrayList;
import java.util.List;

import org.esupportail.emargement.domain.TagTransfertStatut;
import org.esupportail.emargement.repositories.TagTransfertStatutRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class TagTransfertStatutDataInitializer implements CommandLineRunner {

   private final TagTransfertStatutRepository tagTransfertStatutRepository;

   public TagTransfertStatutDataInitializer(TagTransfertStatutRepository tagTransfertStatutRepository) {
    this.tagTransfertStatutRepository = tagTransfertStatutRepository;
   }

   @Override
   public void run(String... args) throws Exception {
    List<TagTransfertStatut> tagTransfertStatuts = new ArrayList<>();
    tagTransfertStatuts.add(new TagTransfertStatut("TRANSFERER", "Transféré"));
    tagTransfertStatuts.add(new TagTransfertStatut("ERREUR", "En Erreur"));
    tagTransfertStatuts.add(new TagTransfertStatut("ANNULE", "Annulé"));
    tagTransfertStatuts.add(new TagTransfertStatut("TRANSF_AUTRE", "A retransférer (sup)"));
    tagTransfertStatuts.add(new TagTransfertStatut("ATRANSFERER", "A (re)transférer (Créa/Mod)"));
    tagTransfertStatuts.add(new TagTransfertStatut("REJET", "Rejet du Transfert"));
    tagTransfertStatutRepository.saveAll(tagTransfertStatuts);
   }
}
