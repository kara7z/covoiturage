BEGIN;

ALTER TABLE user_accounts
  DROP CONSTRAINT IF EXISTS user_accounts_role_check,
  DROP CONSTRAINT IF EXISTS ck_user_account_role_profile;

UPDATE user_accounts
SET role = CASE role WHEN 'DRIVER' THEN 'CONDUCTEUR' WHEN 'PASSENGER' THEN 'PASSAGER' END
WHERE role IN ('DRIVER', 'PASSENGER');

ALTER TABLE user_accounts
  ADD CONSTRAINT ck_user_account_role_profile CHECK (
    (role = 'CONDUCTEUR' AND driver_id IS NOT NULL AND passenger_id IS NULL)
    OR (role = 'PASSAGER' AND passenger_id IS NOT NULL AND driver_id IS NULL)
  );

COMMIT;
