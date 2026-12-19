package by.magofrays.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@Builder
@Entity
@AllArgsConstructor
@NoArgsConstructor
public class Family {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String familyName;

    @OneToMany(mappedBy = "family")
    @Fetch(FetchMode.SUBSELECT)
    @Builder.Default
    private Set<FamilyMember> members = new LinkedHashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    private Member createdBy;

    @OneToMany(mappedBy = "family")
    @Builder.Default
    private List<Role> roles = new ArrayList<>();

    public void addMember(FamilyMember familyMember) {
        familyMember.setAddedAt(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        members.add(familyMember);
    }
}
