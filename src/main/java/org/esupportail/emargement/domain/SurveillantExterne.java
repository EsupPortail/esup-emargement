package org.esupportail.emargement.domain;

import java.util.Date;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;

/**
 * Surveillant sans compte CAS. Pas de clé étrangère vers Context ou UserApp :
 * les suppressions existantes ne sont pas bloquées.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = { "contextId", "email" }))
public class SurveillantExterne {

	/** Préfixe de l'eppn technique tant qu'aucun compte n'est rattaché. */
	public static final String PREFIXE = "ext_";

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	private Long contextId;

	private String email;

	private String nom;

	private String prenom;

	private String eppn;

	private Date dateCreation;

	public boolean isRattache() {
		return eppn != null && !eppn.startsWith(PREFIXE);
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getContextId() {
		return contextId;
	}

	public void setContextId(Long contextId) {
		this.contextId = contextId;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getNom() {
		return nom;
	}

	public void setNom(String nom) {
		this.nom = nom;
	}

	public String getPrenom() {
		return prenom;
	}

	public void setPrenom(String prenom) {
		this.prenom = prenom;
	}

	public String getEppn() {
		return eppn;
	}

	public void setEppn(String eppn) {
		this.eppn = eppn;
	}

	public Date getDateCreation() {
		return dateCreation;
	}

	public void setDateCreation(Date dateCreation) {
		this.dateCreation = dateCreation;
	}
}
