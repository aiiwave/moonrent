CREATE TABLE role_grant (
  id          uuid PRIMARY KEY,
  user_id     uuid        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
  granted_by  uuid        REFERENCES app_user (id) ON DELETE SET NULL,
  old_role    text        NOT NULL,
  new_role    text        NOT NULL,
  created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX role_grant_user_idx ON role_grant (user_id);

CREATE SEQUENCE rental_key_seq START 1001;
