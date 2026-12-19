package by.magofrays.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ExternalIdentity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private PersonalInfo personalInfo;

    @Enumerated(EnumType.STRING)
    @Column(length = 32, nullable = false)
    private IdentityProvider provider;

    @Column(nullable = false)
    private String subject;

    public ExternalIdentity(PersonalInfo personalInfo, IdentityProvider provider, String subject) {
        this.personalInfo = personalInfo;
        this.provider = provider;
        this.subject = subject;
    }
}
