-- The driver's license is now stored as one embedded value object of the RenterAccount aggregate:
-- a renter without a license has ALL license_* columns NULL (Hibernate then loads driverLicense as null).
-- license_verified therefore becomes nullable, and existing "no license" rows get NULL instead of FALSE.
ALTER TABLE accounts.renter_accounts
    ALTER COLUMN license_verified DROP NOT NULL,
    ALTER COLUMN license_verified DROP DEFAULT;

UPDATE accounts.renter_accounts
SET license_verified = NULL
WHERE license_number IS NULL;
