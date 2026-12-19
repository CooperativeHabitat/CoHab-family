--liquibase formatted sql

--changeset magofrays:external-identities-and-global-roles
ALTER TABLE personal_info ADD COLUMN email varchar(255);

INSERT INTO personal_info (member_id, firstname, lastname)
SELECT id, '', ''
FROM member
WHERE (email IS NOT NULL OR google_subject IS NOT NULL)
    AND NOT EXISTS (SELECT 1 FROM personal_info p WHERE p.member_id = member.id);

UPDATE personal_info p SET email = m.email FROM member m WHERE p.member_id = m.id;

CREATE TABLE external_identity (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    personal_info_id uuid NOT NULL REFERENCES personal_info(id) ON DELETE CASCADE,
    provider varchar(32) NOT NULL,
    subject varchar(255) NOT NULL,
    UNIQUE (provider, subject)
);
CREATE INDEX external_identity_personal_info_idx ON external_identity(personal_info_id);

INSERT INTO external_identity (personal_info_id, provider, subject)
SELECT p.id, 'GOOGLE', m.google_subject
FROM member m JOIN personal_info p ON p.member_id = m.id
WHERE m.google_subject IS NOT NULL;

INSERT INTO global_authority (name, description) VALUES
    ('ADMIN', 'Администратор CoHab'),
    ('VERIFIED_USER', 'Пользователь с доступом к основным операциям CoHab')
ON CONFLICT (name) DO NOTHING;

INSERT INTO global_authorities_mapping (member_id, global_authority_id)
SELECT m.id, a.id FROM member m CROSS JOIN global_authority a
WHERE (a.name = 'ADMIN' AND m.super_role = 2)
   OR (a.name = 'VERIFIED_USER' AND (
        m.super_role IN (1, 2) OR m.email IS NOT NULL OR m.google_subject IS NOT NULL
   ))
ON CONFLICT DO NOTHING;

ALTER TABLE member DROP COLUMN email, DROP COLUMN google_subject, DROP COLUMN super_role;
