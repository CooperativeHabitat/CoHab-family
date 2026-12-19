--liquibase formatted sql

--changeset magofrays:family-invitations-and-active-tasks logicalFilePath:db/3.0/03-complete-upgrade.sql
CREATE TABLE invitation (
    family_id uuid PRIMARY KEY REFERENCES family(id) ON DELETE CASCADE,
    invitation_code varchar(255) NOT NULL UNIQUE,
    num_members integer NOT NULL CHECK (num_members > 0),
    expires_at timestamp NOT NULL
);

CREATE INDEX family_member_family_id_idx ON family_member(family_id);
CREATE INDEX task_active_family_member_deadline_idx ON task(created_by_id, due_date, id)
    WHERE is_checked IS NOT TRUE;

-- Resolve historic cross-family task assignments before using the existing FK cascades.
UPDATE task t
SET issued_to_id = t.created_by_id
FROM family_member creator, family_member assignee
WHERE creator.id = t.created_by_id AND assignee.id = t.issued_to_id
    AND creator.family_id <> assignee.family_id;

DELETE FROM family_member_roles mapping
USING family_member fm, role r
WHERE mapping.family_member_id = fm.id AND mapping.roles_id = r.id AND fm.family_id <> r.family_id;
