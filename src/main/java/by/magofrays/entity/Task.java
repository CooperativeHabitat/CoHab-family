package by.magofrays.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
public class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private String taskName;
    private String description;
    @ManyToOne(fetch = FetchType.LAZY)
    private FamilyMember createdBy;
    @ManyToOne(fetch = FetchType.LAZY)
    private FamilyMember issuedTo;
    private LocalDateTime createdDate;
    private LocalDateTime dueDate;

    private Boolean isMarked;
    private Boolean isChecked;
}
