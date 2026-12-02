package org.esupportail.emargement.services;

import java.util.List;

import javax.annotation.Resource;

import org.esupportail.emargement.domain.Context;
import org.esupportail.emargement.domain.TagTransfert;
import org.esupportail.emargement.repositories.TagTransfertEtudiantSessionRepository;
import org.esupportail.emargement.repositories.TagTransfertRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TagTransfertService {

	@Autowired
	TagTransfertRepository tagTransfertRepository;

	@Autowired
	TagTransfertEtudiantSessionRepository tagTransfertEtudiantSessionRepository;

	@Resource
	ContextService contextService;

	public List<TagTransfert> getAllTagTransferts() {
		Context context = contextService.getcurrentContext();
		return tagTransfertRepository.findAllByContext(context);
	}

	public List<TagTransfert> getManualTagTransferts() {
		Context context = contextService.getcurrentContext();
		return tagTransfertRepository.findAllManualByContext(context);
	}

	public Page<TagTransfert> getTagTransferts(Pageable pageable) {
		Context context = contextService.getcurrentContext();
		return tagTransfertRepository.findAllByContext(context, pageable);
	}

	public TagTransfert getTagTransfert(Long id) {
		return tagTransfertRepository.findByIdAndContext(id, contextService.getcurrentContext()).orElse(null);
	}

	public TagTransfert createTagTransfert(TagTransfert tagTransfert) {
		tagTransfert.setId(null);
		tagTransfert.setContext(contextService.getcurrentContext());
		return tagTransfertRepository.save(tagTransfert);
	}

	public TagTransfert updateTagTransfert(Long id, TagTransfert form) {
		TagTransfert existing = getTagTransfert(id);
		if (existing == null) {
			return null;
		}
		existing.setLibelleTag(form.getLibelleTag());
		existing.setCodeTag(form.getCodeTag());
		existing.setManual(form.isManual());
		return tagTransfertRepository.save(existing);
	}

	@Transactional
	public void deleteTagTransfert(TagTransfert tagTransfert) {
		if (tagTransfertEtudiantSessionRepository.existsByTagTransfert(tagTransfert)) {
			throw new DataIntegrityViolationException("Le service de transfert est utilisé");
		}
		tagTransfertRepository.delete(tagTransfert);
	}
}
