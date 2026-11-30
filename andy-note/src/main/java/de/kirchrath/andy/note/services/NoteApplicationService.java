package de.kirchrath.andy.note.services;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.note.dto.LifeAreaDto;
import de.kirchrath.andy.note.dto.NoteDto;
import de.kirchrath.andy.note.dto.NoteListDto;
import de.kirchrath.andy.note.dto.NoteStatusDto;
import de.kirchrath.andy.note.dto.NoteUpdateDto;

@Service
public class NoteApplicationService {

    private final NoteDomainService noteDomainService;

    public NoteApplicationService(NoteDomainService noteDomainService) {
        this.noteDomainService = noteDomainService;
    }

    public NoteListDto listNotes(
            NoteStatusDto status, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        return noteDomainService.listNotes(status, areas, project, tag, pageable);
    }

    public NoteDto getNote(UUID id) {
        return noteDomainService.getNote(id);
    }

    public NoteDto updateNote(UUID id, NoteUpdateDto update) {
        return noteDomainService.updateNote(id, update);
    }

    public NoteDto archiveNote(UUID id) {
        return noteDomainService.archiveNote(id);
    }

    public NoteDto restoreNote(UUID id) {
        return noteDomainService.restoreNote(id);
    }

    public List<String> listTags(List<LifeAreaDto> areas) {
        return noteDomainService.listTags(areas);
    }
}
