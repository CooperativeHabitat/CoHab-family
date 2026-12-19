package by.magofrays.repository;

import by.magofrays.entity.GlobalAuthority;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface GlobalAuthorityRepository extends JpaRepository<GlobalAuthority, UUID> {
    Optional<GlobalAuthority> findByName(String name);
}
