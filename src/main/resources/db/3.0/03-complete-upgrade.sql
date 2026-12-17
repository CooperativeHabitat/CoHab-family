--liquibase formatted sql

--changeset magofrays:member-google-and-authorities
ALTER TABLE member ADD COLUMN email varchar(255);
ALTER TABLE member ADD COLUMN google_subject varchar(255) UNIQUE;
ALTER TABLE member ALTER COLUMN password DROP NOT NULL;
ALTER TABLE personal_info ALTER COLUMN birth_date DROP NOT NULL;

CREATE TABLE global_authority (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name varchar(255) NOT NULL UNIQUE,
    description varchar(255),
    created_at timestamptz NOT NULL DEFAULT current_timestamp
);

CREATE TABLE global_authorities_mapping (
    member_id uuid NOT NULL REFERENCES member(id) ON DELETE CASCADE,
    global_authority_id uuid NOT NULL REFERENCES global_authority(id) ON DELETE CASCADE,
    PRIMARY KEY (member_id, global_authority_id)
);

--changeset magofrays:normalize-legacy-role-accesses
-- The 2.0 migration stored an old smallint array as one string, for example '{0,3}'.
UPDATE role r
SET access_list = ARRAY(
    SELECT DISTINCT CASE
        WHEN token ~ '^[0-9]{1,2}$' THEN (ARRAY[
            'ADD_MEMBER', 'REMOVE_MEMBER', 'RENAME_FAMILY', 'MANAGE_ROLE',
            'MANAGE_MEMBER_ROLES', 'GENERATE_INVITE_LINK', 'SHOW_MEMBERS', 'SHOW_CHAT',
            'UPDATE_TASK', 'DELETE_TASK', 'SHOW_TASKS', 'CREATE_TASK', 'ASSIGN_TASK',
            'DELETE_MESSAGE', 'REACT_MESSAGE', 'CREATE_MESSAGE', 'EDIT_MESSAGE'
        ])[token::int + 1]
        ELSE token
    END
    FROM unnest(r.access_list) AS entry(value)
    CROSS JOIN LATERAL regexp_split_to_table(trim(BOTH '{}' FROM entry.value), ',') AS split(token)
    WHERE token <> ''
)
WHERE EXISTS (SELECT 1 FROM unnest(r.access_list) AS entry(value) WHERE entry.value LIKE '{%');

--changeset magofrays:family-invitations-and-active-tasks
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
