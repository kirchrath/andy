package de.kirchrath.andy.note.services;

import de.kirchrath.andy.note.api.NoteEventDto;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.api.AnalysisNoteEventDto;
import de.kirchrath.andy.note.api.NoteStatusDto;
import de.kirchrath.andy.note.dto.NoteDto;
import de.kirchrath.andy.note.dto.NoteListDto;
import de.kirchrath.andy.note.dto.NoteUpdateDto;

@Service
public class NoteApplicationService {

    private final NoteDomainService domainService;

    public NoteApplicationService(NoteDomainService domainService) {
        this.domainService = domainService;
    }

    public void removeRejectedProject(UUID projectId) {
        domainService.removeRejectedProject(projectId);
    }

    public void createFromAnalysis(AnalysisNoteEventDto event) {
        domainService.createFromAnalysis(event);
    }

    public NoteListDto listNotes(NoteStatusDto status, String tag, UUID project, Pageable pageable) {
        return domainService.listNotes(status, tag, project, pageable);
    }

    public List<String> listTags() {
        return domainService.listTags();
    }

    public NoteDto getNote(UUID id) {
        return domainService.getNote(id);
    }

    public NoteDto updateNote(UUID id, NoteUpdateDto update) {
        return domainService.updateNote(id, update);
    }

    public NoteDto archiveNote(UUID id) {
        return domainService.archiveNote(id);
    }

    public NoteDto restoreNote(UUID id) {
        return domainService.restoreNote(id);
    }

    public List<NoteEventDto> events() {
        return domainService.events();
    }
}
