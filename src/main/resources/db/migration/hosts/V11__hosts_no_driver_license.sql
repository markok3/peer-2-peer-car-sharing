-- Hosts don't drive the car, so they no longer give a driver's license (booking plan v5).
-- The columns stay, with what was entered before; nothing writes them any more. No data is deleted.
COMMENT ON COLUMN hosts.host_accounts.license_country IS 'Unused since V11: hosts have no driver''s license';
COMMENT ON COLUMN hosts.host_accounts.license_number IS 'Unused since V11: hosts have no driver''s license';
COMMENT ON COLUMN hosts.host_accounts.license_first_name IS 'Unused since V11: hosts have no driver''s license';
COMMENT ON COLUMN hosts.host_accounts.license_last_name IS 'Unused since V11: hosts have no driver''s license';
COMMENT ON COLUMN hosts.host_accounts.license_date_of_birth IS 'Unused since V11: hosts have no driver''s license';
COMMENT ON COLUMN hosts.host_accounts.license_expires_on IS 'Unused since V11: hosts have no driver''s license';
