package by.magofrays.repository;

import by.magofrays.entity.ExternalIdentity;
import by.magofrays.entity.IdentityProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface ExternalIdentityRepository extends JpaRepository<ExternalIdentity, UUID> {
    @Query("""
            select i from ExternalIdentity i join fetch i.personalInfo p
            join fetch p.member m left join fetch m.personalInfo left join fetch m.globalAuthorities
            where i.provider = :provider and i.subject = :subject
            """)
    Optional<ExternalIdentity> findByProviderAndSubject(IdentityProvider provider, String subject);
}
