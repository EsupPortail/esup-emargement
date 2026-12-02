package org.esupportail.emargement.domain;

import javax.persistence.Entity;
import javax.persistence.Id;

@Entity
public class TagTransfertStatut {

	@Id
	private String id;

	private String libelle;

	public TagTransfertStatut() {}

	public TagTransfertStatut(String id, String libelle) {
		this.id = id;
		this.libelle = libelle;
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getLibelle() {
		return libelle;
	}

	public void setLibelle(String libelle) {
		this.libelle = libelle;
	}

}
