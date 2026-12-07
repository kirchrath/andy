package de.kirchrath.andy.member.converter;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.member.data.entity.Member;
import de.kirchrath.andy.member.data.entity.MemberRole;
import de.kirchrath.andy.member.data.entity.MemberStatus;
import de.kirchrath.andy.member.dto.MemberAccessDto;
import de.kirchrath.andy.member.dto.MemberListItemDto;

@Component
public class MemberConverter {

    private final MemberMapper memberMapper;

    public MemberConverter(MemberMapper memberMapper) {
        this.memberMapper = memberMapper;
    }

    /** A member invited by an owner; names follow on the first access. */
    public Member invited(UUID accountId, String email) {
        return Member.builder()
                .id(accountId)
                .email(email)
                .role(MemberRole.MEMBER)
                .status(MemberStatus.INVITED)
                .build();
    }

    /** The member as the token shows it on an access: a new one or the given one with the data of the token. */
    public Member accessed(Member member, MemberAccessDto access) {
        return member.toBuilder()
                .id(access.id())
                .email(access.email())
                .firstName(access.firstName())
                .lastName(access.lastName())
                .role(memberMapper.toRole(access.role()))
                .status(MemberStatus.ACTIVE)
                .build();
    }

    public MemberListItemDto toListItemDto(Member member) {
        return memberMapper.toListItemDto(member);
    }
}
