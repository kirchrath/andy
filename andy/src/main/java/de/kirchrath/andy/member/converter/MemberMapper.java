package de.kirchrath.andy.member.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.member.data.entity.Member;
import de.kirchrath.andy.member.data.entity.MemberRole;
import de.kirchrath.andy.member.dto.MemberListItemDto;
import de.kirchrath.andy.platform.api.TenantRole;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface MemberMapper {

    MemberListItemDto toListItemDto(Member member);

    MemberRole toRole(TenantRole role);
}
