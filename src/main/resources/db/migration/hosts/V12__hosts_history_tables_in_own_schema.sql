-- Hosts keeps its own change history: its Envers tables move from the shared audit schema into hosts,
-- next to the tables they track, so the module (data and history) can be extracted on its own.
-- The rows move with the tables. audit.revisions (when and who) stays shared, like the event publication registry.

ALTER TABLE audit.host_accounts_aud SET SCHEMA hosts;
ALTER TABLE audit.uploaded_images_aud SET SCHEMA hosts;
