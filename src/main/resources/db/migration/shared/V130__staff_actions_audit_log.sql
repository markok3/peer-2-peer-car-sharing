-- Support v6: the staff audit log. One row per staff request under /api/v1/admin/** that changed something, searched
-- for accounts or opened one record (a view of personal data). Technical, like audit.revisions: it records who did
-- what, to which record, why (the request's own reason fields) and from where.
-- Append-only: triggers refuse UPDATE, DELETE and TRUNCATE. Not Envers-audited: it is its own history.
CREATE TABLE audit.staff_actions
(
    id            UUID          NOT NULL PRIMARY KEY,
    occurred_at   TIMESTAMP(6)  NOT NULL,
    staff_id      UUID          NOT NULL,
    staff_name    VARCHAR(200),
    kind          VARCHAR(10)   NOT NULL CHECK (kind IN ('CHANGE', 'VIEW', 'SEARCH')),
    action        VARCHAR(200)  NOT NULL,
    http_method   VARCHAR(10)   NOT NULL,
    route         VARCHAR(300)  NOT NULL,
    path          VARCHAR(500)  NOT NULL,
    target_kind   VARCHAR(50),
    target_id     VARCHAR(100),
    case_id       UUID,
    status        INT           NOT NULL,
    succeeded     BOOLEAN       NOT NULL,
    details       TEXT,
    client_ip     VARCHAR(100)
);

CREATE INDEX staff_actions_occurred_idx ON audit.staff_actions (occurred_at DESC);
CREATE INDEX staff_actions_staff_idx ON audit.staff_actions (staff_id, occurred_at DESC);
CREATE INDEX staff_actions_target_idx ON audit.staff_actions (target_id, occurred_at DESC);

CREATE FUNCTION audit.refuse_staff_action_change() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'The staff audit log is append-only: % on % is not allowed', TG_OP, TG_TABLE_NAME;
END;
$$;

CREATE TRIGGER staff_actions_append_only
    BEFORE UPDATE OR DELETE ON audit.staff_actions
    FOR EACH ROW EXECUTE FUNCTION audit.refuse_staff_action_change();
CREATE TRIGGER staff_actions_no_truncate
    BEFORE TRUNCATE ON audit.staff_actions
    FOR EACH STATEMENT EXECUTE FUNCTION audit.refuse_staff_action_change();
