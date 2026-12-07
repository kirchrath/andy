package de.kirchrath.andy.member.services;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.member.dto.MemberAccessDto;
import de.kirchrath.andy.member.dto.MemberInviteDto;
import de.kirchrath.andy.member.dto.MemberListDto;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.TenantRole;

@ServerEdition
@Service
public class MemberApplicationService {

    private final MemberDomainService domainService;

    public MemberApplicationService(MemberDomainService domainService) {
        this.domainService = domainService;
    }

    public MemberListDto list(Pageable pageable) {
        return domainService.list(pageable);
    }

    public ResourceReferenceDto invite(MemberInviteDto invite, TenantRole inviterRole) {
        return domainService.invite(invite, inviterRole);
    }

    public void registerAccess(MemberAccessDto access) {
        domainService.registerAccess(access);
    }
}
