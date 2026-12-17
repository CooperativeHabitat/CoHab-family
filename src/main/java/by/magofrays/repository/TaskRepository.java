package by.magofrays.repository;

import by.magofrays.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    List<Task> findByIssuedTo_Member_Id(UUID memberId);

    List<Task> getTasksByCreatedBy_Family_Id(UUID familyId);

    Optional<Task> findByIdAndCreatedBy_Family_Id(UUID taskId, UUID familyId);

    @Query("""
            select t from Task t
            where t.createdBy.family.id = :familyId and t.isChecked is not true
            order by t.dueDate asc, t.id asc
            """)
    List<Task> findActiveFamilyTasks(@Param("familyId") UUID familyId);

}
