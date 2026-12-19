package by.magofrays.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;
import lombok.Getter;

import java.util.UUID;

@Entity
@Getter
public class GlobalAuthority {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String name;
    private String description;
    @Column(insertable = false, updatable = false)
    private Instant createdAt;
}
