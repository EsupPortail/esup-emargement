package org.esupportail.emargement.domain;

import java.time.LocalDate;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;

/**
 * Compteur anonyme de connexions d'étudiants (rôle USER) : une ligne par jour, par contexte et par
 * combinaison navigateur / système / type d'appareil. Aucune donnée personnelle n'est stockée
 * (ni identifiant utilisateur, ni adresse IP, ni User-Agent, ni version complète, ni modèle d'appareil ; seules les versions majeures sont gardées).
 */
@Entity
@Table(name = "stat_connexion", uniqueConstraints = @UniqueConstraint(name = "uk_stat_connexion", columnNames = {
		"jour", "context", "browser", "browser_major", "os", "os_major", "device_type" }))
public class StatConnexion {

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	@Column(nullable = false)
	private LocalDate jour;

	@Column(name = "context", length = 80, nullable = false)
	private String context;

	@Column(name = "browser", length = 80, nullable = false)
	private String browser;

	@Column(name = "browser_major", length = 20, nullable = false)
	private String browserMajor;

	@Column(name = "os", length = 80, nullable = false)
	private String os;

	@Column(name = "os_major", length = 20, nullable = false)
	private String osMajor;

	/** Ordinateur, iPhone, iPad, Android (téléphone), Android (tablette) ou Autre. */
	@Column(name = "device_type", length = 40, nullable = false)
	private String deviceType;

	@Column(nullable = false)
	private long nb = 1L;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public LocalDate getJour() {
		return jour;
	}

	public void setJour(LocalDate jour) {
		this.jour = jour;
	}

	public String getContext() {
		return context;
	}

	public void setContext(String context) {
		this.context = context;
	}

	public String getBrowser() {
		return browser;
	}

	public void setBrowser(String browser) {
		this.browser = browser;
	}

	public String getBrowserMajor() {
		return browserMajor;
	}

	public void setBrowserMajor(String browserMajor) {
		this.browserMajor = browserMajor;
	}

	public String getOsMajor() {
		return osMajor;
	}

	public void setOsMajor(String osMajor) {
		this.osMajor = osMajor;
	}

	public String getOs() {
		return os;
	}

	public void setOs(String os) {
		this.os = os;
	}

	public String getDeviceType() {
		return deviceType;
	}

	public void setDeviceType(String deviceType) {
		this.deviceType = deviceType;
	}

	public long getNb() {
		return nb;
	}

	public void setNb(long nb) {
		this.nb = nb;
	}
}
