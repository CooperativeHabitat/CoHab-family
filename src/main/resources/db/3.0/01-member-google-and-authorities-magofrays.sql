--liquibase formatted sql

--changeset magofrays:member-google-and-authorities logicalFilePath:db/3.0/03-complete-upgrade.sql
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

