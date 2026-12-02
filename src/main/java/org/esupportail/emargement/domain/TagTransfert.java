package org.esupportail.emargement.domain;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.ManyToOne;

import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

@Entity
@FilterDef(name = "contextFilter", parameters = {@ParamDef(name = "context", type = "long")})
@Filter(name = "contextFilter", condition = "context_id= :context")
public class TagTransfert implements ContextSupport {

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	private String libelleTag;

	private String codeTag;

	@Column(nullable = false, columnDefinition = "boolean default false")
	private boolean isManual = false; 

	@ManyToOne
	private Context context;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getLibelleTag() {
		return libelleTag;
	}

	public void setLibelleTag(String libelleTag) {
		this.libelleTag = libelleTag;
	}

	public String getCodeTag() {
		return codeTag;
	}

	public void setCodeTag(String codTag) {
		this.codeTag = codTag;
	}

	public boolean isManual() {
		return isManual;
	}

	public void setManual(boolean isManual) {
		this.isManual = isManual;
	}

	@Override
	public Context getContext() {
		return context;
	}

	@Override
	public void setContext(Context context) {
		this.context = context;
	}

}
