package de.kirchrath.andy.member.data.repository;

import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.member.data.entity.Member;

public interface MemberRepository extends ListCrudRepository<Member, UUID>, PagingAndSortingRepository<Member, UUID> {

    boolean existsByEmail(String email);
}
