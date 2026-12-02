package org.esupportail.emargement.domain;

import java.time.LocalDateTime;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Index;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

@Entity
@Table(indexes = @Index(name = "idx_ttes_tag_check_id", columnList = "tag_check_id"))
@FilterDef(name = "contextFilter", parameters = {@ParamDef(name = "context", type = "long")})
@Filter(name = "contextFilter", condition = "context_id= :context")
public class TagTransfertEtudiantSession implements ContextSupport {

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	@ManyToOne
	private Context context;

	@ManyToOne
	private TagTransfert tagTransfert;

	@ManyToOne
	private TagTransfertStatut tagTransfertStatut;

	@ManyToOne
	@JoinColumn(name = "tag_check_id")
	@OnDelete(action = OnDeleteAction.CASCADE)
	private TagCheck tagCheck;

	private LocalDateTime dateCreation;

	private LocalDateTime dateModif;

	@ManyToOne
	@JoinColumn(name = "user_creation_id")
	private UserApp userCreation;

	@ManyToOne
	@JoinColumn(name = "user_modif_id")
	private UserApp userModif;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Context getContext() {
		return context;
	}

	public void setContext(Context context) {
		this.context = context;
	}

	public TagTransfert getTagTransfert() {
		return tagTransfert;
	}

	public void setTagTransfert(TagTransfert tagTransfert) {
		this.tagTransfert = tagTransfert;
	}

	public TagTransfertStatut getTagTransfertStatut() {
		return tagTransfertStatut;
	}

	public void setTagTransfertStatut(TagTransfertStatut tagTransfertStatut) {
		this.tagTransfertStatut = tagTransfertStatut;
	}

	public TagCheck getTagCheck() {
		return tagCheck;
	}

	public void setTagCheck(TagCheck tagCheck) {
		this.tagCheck = tagCheck;
	}

	public LocalDateTime getDateCreation() {
		return dateCreation;
	}

	public void setDateCreation(LocalDateTime dateCreation) {
		this.dateCreation = dateCreation;
	}

	public LocalDateTime getDateModif() {
		return dateModif;
	}

	public void setDateModif(LocalDateTime dateModif) {
		this.dateModif = dateModif;
	}

	public UserApp getUserCreation() {
		return userCreation;
	}

	public void setUserCreation(UserApp userCreation) {
		this.userCreation = userCreation;
	}

	public UserApp getUserModif() {
		return userModif;
	}

	public void setUserModif(UserApp userModif) {
		this.userModif = userModif;
	}

}
