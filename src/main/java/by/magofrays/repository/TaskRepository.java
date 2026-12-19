package by.magofrays.repository;

import by.magofrays.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    @Query("""
            select t from Task t
            join fetch t.createdBy creator join fetch creator.member author left join fetch author.personalInfo
            join fetch t.issuedTo assignee join fetch assignee.member recipient left join fetch recipient.personalInfo
            where recipient.id = :memberId
            """)
    List<Task> findAssignedTo(UUID memberId);

    @Query("""
            select t from Task t
            join fetch t.createdBy creator join fetch creator.member author left join fetch author.personalInfo
            join fetch t.issuedTo assignee join fetch assignee.member recipient left join fetch recipient.personalInfo
            where t.id = :taskId and creator.family.id = :familyId
            """)
    Optional<Task> findFamilyTask(UUID taskId, UUID familyId);

    @Query("""
            select t from Task t
            join fetch t.createdBy creator join fetch creator.member author left join fetch author.personalInfo
            join fetch t.issuedTo assignee join fetch assignee.member recipient left join fetch recipient.personalInfo
            where t.id = :taskId
            """)
    Optional<Task> findWithParticipants(UUID taskId);

    @Query("""
            select count(t) > 0 from Task t
            where t.createdBy.family.id = :familyId and t.id = :taskId and t.createdBy.id = :membershipId
            """)
    boolean isAuthor(UUID familyId, UUID taskId, UUID membershipId);

    @Query("""
            select t from Task t
            join fetch t.createdBy creator join fetch creator.member author left join fetch author.personalInfo
            join fetch t.issuedTo assignee join fetch assignee.member recipient left join fetch recipient.personalInfo
            where creator.family.id = :familyId
              and coalesce(t.isChecked, false) = coalesce(:checked, t.isChecked, false)
              and coalesce(t.isMarked, false) = coalesce(:marked, t.isMarked, false)
              and t.issuedTo.id = coalesce(:issuedTo, t.issuedTo.id)
              and t.createdBy.id = coalesce(:createdBy, t.createdBy.id)
              and t.dueDate >= coalesce(:dueFrom, t.dueDate)
              and t.dueDate <= coalesce(:dueTo, t.dueDate)
            order by t.dueDate asc, t.id asc
            """)
    List<Task> findFamilyTasks(UUID familyId, Boolean checked, Boolean marked, UUID issuedTo, UUID createdBy,
                               LocalDateTime dueFrom, LocalDateTime dueTo);
}
