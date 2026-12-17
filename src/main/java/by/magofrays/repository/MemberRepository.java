package by.magofrays.repository;

import by.magofrays.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface MemberRepository extends JpaRepository<Member, UUID> {
    Optional<Member> findByUsername(String username);

    Optional<Member> findByGoogleSubject(String googleSubject);

    @Modifying
    @Query(value = """
            INSERT INTO member (username, email, google_subject, super_role)
            VALUES (:username, :email, :subject, :role)
            ON CONFLICT (google_subject) DO NOTHING
            """, nativeQuery = true)
    int insertGoogleMember(String username, String email, String subject, int role);
}
