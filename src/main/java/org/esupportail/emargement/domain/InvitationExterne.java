package org.esupportail.emargement.domain;

import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.ManyToOne;

@Entity
public class InvitationExterne {

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	@ManyToOne(optional = false)
	private SurveillantExterne surveillant;

	private Long sessionLocationId;

	/** Seul le hash du token est conservé. */
	@Column(unique = true, length = 64)
	private String tokenHash;

	private Date dateCreation;

	private Date dateExpiration;

	private Date dateUtilisation;

	private Date dateRevocation;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public SurveillantExterne getSurveillant() {
		return surveillant;
	}

	public void setSurveillant(SurveillantExterne surveillant) {
		this.surveillant = surveillant;
	}

	public Long getSessionLocationId() {
		return sessionLocationId;
	}

	public void setSessionLocationId(Long sessionLocationId) {
		this.sessionLocationId = sessionLocationId;
	}

	public String getTokenHash() {
		return tokenHash;
	}

	public void setTokenHash(String tokenHash) {
		this.tokenHash = tokenHash;
	}

	public Date getDateCreation() {
		return dateCreation;
	}

	public void setDateCreation(Date dateCreation) {
		this.dateCreation = dateCreation;
	}

	public Date getDateExpiration() {
		return dateExpiration;
	}

	public void setDateExpiration(Date dateExpiration) {
		this.dateExpiration = dateExpiration;
	}

	public Date getDateUtilisation() {
		return dateUtilisation;
	}

	public void setDateUtilisation(Date dateUtilisation) {
		this.dateUtilisation = dateUtilisation;
	}

	public Date getDateRevocation() {
		return dateRevocation;
	}

	public void setDateRevocation(Date dateRevocation) {
		this.dateRevocation = dateRevocation;
	}
}
