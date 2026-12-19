--liquibase formatted sql

--changeset magofrays:normalize-legacy-role-accesses logicalFilePath:db/3.0/03-complete-upgrade.sql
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

