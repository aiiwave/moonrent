DELETE FROM app_user WHERE role = 'AGENT' AND username = 'agent';
UPDATE app_user SET role = 'USER' WHERE role = 'AGENT';

ALTER TABLE app_user DROP CONSTRAINT app_user_role_known;
ALTER TABLE app_user ADD CONSTRAINT app_user_role_known CHECK (role IN ('USER', 'MANAGER', 'ADMIN'));

COMMENT ON COLUMN app_user.role IS 'USER (customer), MANAGER (grants access, approves), ADMIN (read-only overview)';
