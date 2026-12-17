--liquibase formatted sql

--changeset magofrays:create-refresh-sessions
CREATE TABLE refresh_session (
    id uuid PRIMARY KEY,
    member_id uuid NOT NULL REFERENCES member(id) ON DELETE CASCADE,
    token_hash varchar(64) NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL
);

CREATE INDEX refresh_session_member_idx ON refresh_session(member_id);
CREATE INDEX refresh_session_expires_at_idx ON refresh_session(expires_at);
