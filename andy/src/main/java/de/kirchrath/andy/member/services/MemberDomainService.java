package de.kirchrath.andy.member.services;

import java.util.Locale;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.member.converter.MemberConverter;
import de.kirchrath.andy.member.data.entity.Member;
import de.kirchrath.andy.member.data.repository.MemberRepository;
import de.kirchrath.andy.member.dto.MemberAccessDto;
import de.kirchrath.andy.member.dto.MemberInviteDto;
import de.kirchrath.andy.member.dto.MemberListDto;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.member.exception.MemberConflictException;
import de.kirchrath.andy.member.exception.MemberForbiddenException;
import de.kirchrath.andy.member.outbound.MemberAccounts;
import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantRole;

@ServerEdition
@Service
@Transactional
public class MemberDomainService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc(Member::email), Sort.Order.asc(Member::id));

    private final MemberRepository repository;
    private final MemberConverter converter;
    private final MemberAccounts accounts;
    private final TenantContext context;

    public MemberDomainService(MemberRepository repository, MemberConverter converter, MemberAccounts accounts,
            TenantContext context) {
        this.repository = repository;
        this.converter = converter;
        this.accounts = accounts;
        this.context = context;
    }

    @Transactional(readOnly = true)
    public MemberListDto list(Pageable pageable) {
        var members = repository.findAll(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER));
        var items = members.getContent().stream().map(converter::toListItemDto).toList();
        return new MemberListDto(items, members.getTotalPages(), members.getTotalElements());
    }

    /** An owner invites a person as member of the tenant of the context. */
    public ResourceReferenceDto invite(MemberInviteDto invite, TenantRole inviterRole) {
        if (inviterRole != TenantRole.OWNER) {
            throw new MemberForbiddenException("Only an owner may invite members");
        }
        var email = invite.email().trim().toLowerCase(Locale.ROOT);
        if (repository.existsByEmail(email)) {
            throw new MemberConflictException("The e-mail is a member of the tenant already");
        }
        var accountId = accounts.addMember(context.current().orElseThrow(), email);
        repository.save(converter.invited(accountId, email));
        return new ResourceReferenceDto(accountId);
    }

    /** Keeps the member list as the token of an accessing member shows it; a first access makes a member active. */
    public void registerAccess(MemberAccessDto access) {
        var existing = repository.findById(access.id());
        var accessed = converter.accessed(existing.orElseGet(Member.builder()::build), access);
        if (existing.filter(accessed::equals).isEmpty()) {
            repository.save(accessed);
        }
    }
}
