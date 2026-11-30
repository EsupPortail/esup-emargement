package org.esupportail.emargement.domain.dto;

import org.esupportail.emargement.domain.TagCheck;
import java.util.List;

public class ResultatAssiduiteDTO {
    
    private final List<TagCheck> tagChecks;
    private final boolean isTransfertEnabled;

    public ResultatAssiduiteDTO(List<TagCheck> tagChecks, boolean isTransfertEnabled) {
        this.tagChecks = tagChecks;
        this.isTransfertEnabled = isTransfertEnabled;
    }

    public List<TagCheck> getTagChecks() { return tagChecks; }
    public boolean isTransfertEnabled() { return isTransfertEnabled; }
}