-- Listing keeps its own change history: its Envers tables move from the shared audit schema into listing,
-- next to the tables they track, so the module (data and history) can be extracted on its own.
-- The rows move with the tables. audit.revisions (when and who) stays shared, like the event publication registry.

ALTER TABLE audit.listings_aud SET SCHEMA listing;
ALTER TABLE audit.hosts_aud SET SCHEMA listing;
ALTER TABLE audit.host_images_aud SET SCHEMA listing;
