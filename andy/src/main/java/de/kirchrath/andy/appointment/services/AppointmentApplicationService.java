package de.kirchrath.andy.appointment.services;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto;
import de.kirchrath.andy.appointment.dto.AppointmentDto;
import de.kirchrath.andy.source.api.SourceAppointmentEventDto;
import de.kirchrath.andy.appointment.dto.AppointmentListDto;
import de.kirchrath.andy.appointment.dto.AppointmentPeriodDto;
import de.kirchrath.andy.appointment.dto.AppointmentUpdateDto;

@Service
public class AppointmentApplicationService {

    private final AppointmentDomainService domainService;

    public AppointmentApplicationService(AppointmentDomainService domainService) {
        this.domainService = domainService;
    }

    public void removeRejectedProject(UUID projectId) {
        domainService.removeRejectedProject(projectId);
    }

    public void createFromAnalysis(AnalysisAppointmentEventDto event) {
        domainService.createFromAnalysis(event);
    }

    public void applyFromSource(SourceAppointmentEventDto event) {
        domainService.applyFromSource(event);
    }

    public AppointmentListDto listAppointments(AppointmentPeriodDto period, String tag, UUID project, Pageable pageable) {
        return domainService.listAppointments(period, tag, project, pageable);
    }

    public List<String> listTags() {
        return domainService.listTags();
    }

    public AppointmentListDto listAppointmentsInRange(OffsetDateTime from, OffsetDateTime to) {
        return domainService.listAppointmentsInRange(from, to);
    }

    public AppointmentDto getAppointment(UUID id) {
        return domainService.getAppointment(id);
    }

    public AppointmentDto updateAppointment(UUID id, AppointmentUpdateDto update) {
        return domainService.updateAppointment(id, update);
    }

    public AppointmentDto cancelAppointment(UUID id) {
        return domainService.cancelAppointment(id);
    }

    public AppointmentDto restoreAppointment(UUID id) {
        return domainService.restoreAppointment(id);
    }

    public List<AppointmentEventDto> events() {
        return domainService.events();
    }
}
