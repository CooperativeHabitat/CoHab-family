package by.magofrays.repository;

import by.magofrays.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface MemberRepository extends JpaRepository<Member, UUID> {
    @Query("""
            select m from Member m left join fetch m.personalInfo left join fetch m.globalAuthorities
            where m.username = :username
            """)
    Optional<Member> findByUsername(String username);

    @Query("""
            select m from Member m left join fetch m.personalInfo left join fetch m.globalAuthorities
            where m.id = :id
            """)
    Optional<Member> findProfileWithAuthorities(UUID id);
}
