package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.core.dto.InboundEventListDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.dto.ManualInputDataDto;
import de.kirchrath.andy.core.dto.ResourceReferenceDto;
import de.kirchrath.andy.core.dto.mail.EmailEventDto;

@Service
public class InboundEventApplicationService {

    private final InboundEventDomainService inboundEventDomainService;

    public InboundEventApplicationService(InboundEventDomainService inboundEventDomainService) {
        this.inboundEventDomainService = inboundEventDomainService;
    }

    public ResourceReferenceDto createManualInboundEvent(ManualInputDataDto input) {
        return inboundEventDomainService.createManualInboundEvent(input);
    }

    public void createMailInboundEvent(EmailEventDto email) {
        inboundEventDomainService.createMailInboundEvent(email);
    }

    public void retryInboundEvent(UUID inboundEventId) {
        inboundEventDomainService.retryInboundEvent(inboundEventId);
    }

    public InboundEventListDto listInboundEvents(List<LifeAreaDto> areas, Pageable pageable) {
        return inboundEventDomainService.listInboundEvents(areas, pageable);
    }
}
