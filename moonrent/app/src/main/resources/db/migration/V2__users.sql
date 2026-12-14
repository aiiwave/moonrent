CREATE TABLE app_user (
  id             uuid PRIMARY KEY,
  username       text        NOT NULL UNIQUE,
  email          text        NOT NULL UNIQUE,
  password_hash  text        NOT NULL,
  full_name      text        NOT NULL,
  phone          text,
  role           text        NOT NULL DEFAULT 'USER',
  status         text        NOT NULL DEFAULT 'ACTIVE',
  created_at     timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT app_user_role_known     CHECK (role IN ('USER', 'AGENT', 'MANAGER', 'ADMIN')),
  CONSTRAINT app_user_status_known   CHECK (status IN ('ACTIVE', 'BLOCKED')),
  CONSTRAINT app_user_username_lower CHECK (username = lower(username)),
  CONSTRAINT app_user_email_lower    CHECK (email = lower(email))
);

COMMENT ON TABLE  app_user               IS 'Registered people. password_hash is BCrypt, never a plain password.';
COMMENT ON COLUMN app_user.role          IS 'USER (customer), AGENT, MANAGER (grants access, approves), ADMIN (read-only overview)';
COMMENT ON COLUMN app_user.status        IS 'BLOCKED users cannot log in';

ALTER TABLE rental_request
  ADD COLUMN customer_id uuid REFERENCES app_user (id) ON DELETE SET NULL;

CREATE INDEX rental_request_customer_idx ON rental_request (customer_id);
CREATE INDEX rental_request_status_idx   ON rental_request (status);
