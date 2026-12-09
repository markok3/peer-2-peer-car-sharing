-- Migration step 11 (docs/architecture/migration-step-11-trips-service-v1.md): the modules that became services keep
-- their data in their own databases. Their schemas here are archived, not dropped (no hard deletes): renamed to
-- retired_<module>, with their history tables (<table>_aud) inside. A fresh database never had them.
DO $$
DECLARE
    module text;
BEGIN
    FOREACH module IN ARRAY ARRAY['renters', 'hosts', 'listing', 'favourites', 'media', 'notifications', 'messaging',
                                  'reviews', 'support']
    LOOP
        IF EXISTS (SELECT 1 FROM information_schema.schemata WHERE schema_name = module) THEN
            EXECUTE format('ALTER SCHEMA %I RENAME TO %I', module, 'retired_' || module);
        END IF;
    END LOOP;
END
$$;
