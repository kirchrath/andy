package de.kirchrath.andy.appointment.services;

import java.util.List;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.appointment.dto.AppointmentDto;
import de.kirchrath.andy.appointment.dto.AppointmentListDto;
import de.kirchrath.andy.appointment.dto.AppointmentPeriodDto;
import de.kirchrath.andy.appointment.dto.AppointmentUpdateDto;
import de.kirchrath.andy.appointment.dto.LifeAreaDto;

@Service
public class AppointmentApplicationService {

    private final AppointmentDomainService appointmentDomainService;

    public AppointmentApplicationService(AppointmentDomainService appointmentDomainService) {
        this.appointmentDomainService = appointmentDomainService;
    }

    public AppointmentListDto listAppointments(
            AppointmentPeriodDto period, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        return appointmentDomainService.listAppointments(period, areas, project, tag, pageable);
    }

    public AppointmentListDto listAppointmentsInRange(
            OffsetDateTime from, OffsetDateTime to, List<LifeAreaDto> areas, UUID project) {
        return appointmentDomainService.listAppointmentsInRange(from, to, areas, project);
    }

    public AppointmentDto getAppointment(UUID id) {
        return appointmentDomainService.getAppointment(id);
    }

    public AppointmentDto updateAppointment(UUID id, AppointmentUpdateDto update) {
        return appointmentDomainService.updateAppointment(id, update);
    }

    public AppointmentDto cancelAppointment(UUID id) {
        return appointmentDomainService.cancelAppointment(id);
    }

    public AppointmentDto restoreAppointment(UUID id) {
        return appointmentDomainService.restoreAppointment(id);
    }

    public List<String> listTags(List<LifeAreaDto> areas) {
        return appointmentDomainService.listTags(areas);
    }
}
