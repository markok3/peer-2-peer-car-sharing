-- Host profile photos everywhere: Hosts publishes HostPublicProfileChanged (first name, photo thumbnail) and remembers
-- when it last did, so accounts opened before the event existed are shared once on startup (PublicProfileBackfillJob).
-- Host profile photo migrations use versions V70-V79 (spring.flyway.out-of-order: true, parallel branches).
ALTER TABLE hosts.host_accounts
    ADD COLUMN public_profile_shared_at TIMESTAMP(6);

ALTER TABLE hosts.host_accounts_aud
    ADD COLUMN public_profile_shared_at TIMESTAMP(6);
