-- Module balances: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole balances schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA balances;

CREATE FUNCTION balances.check_entry_balanced() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF (SELECT COALESCE(SUM(amount_minor), 0) FROM balances.postings WHERE entry_id = NEW.id) <> 0
        OR (SELECT COUNT(*) FROM balances.postings WHERE entry_id = NEW.id) < 2 THEN
        RAISE EXCEPTION 'Ledger entry % does not balance', NEW.id;
    END IF;
    RETURN NULL;
END;
$$;

CREATE FUNCTION balances.refuse_ledger_change() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'The ledger is append-only: % on % is not allowed', TG_OP, TG_TABLE_NAME;
END;
$$;

CREATE TABLE balances.host_balances (
    host_id uuid NOT NULL,
    currency character varying(3) NOT NULL,
    pending_minor bigint DEFAULT 0 NOT NULL,
    available_minor bigint DEFAULT 0 NOT NULL,
    paid_out_minor bigint DEFAULT 0 NOT NULL,
    last_entry_at timestamp(6) without time zone,
    frozen boolean DEFAULT false NOT NULL,
    frozen_reason character varying(300),
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    disputed_minor bigint DEFAULT 0 NOT NULL,
    CONSTRAINT host_balances_disputed_minor_check CHECK ((disputed_minor >= 0)),
    CONSTRAINT host_balances_paid_out_minor_check CHECK ((paid_out_minor >= 0)),
    CONSTRAINT host_balances_pending_minor_check CHECK ((pending_minor >= 0))
);

CREATE TABLE balances.host_balances_aud (
    rev bigint NOT NULL,
    revtype smallint,
    host_id uuid NOT NULL,
    currency character varying(3) NOT NULL,
    pending_minor bigint,
    available_minor bigint,
    paid_out_minor bigint,
    last_entry_at timestamp(6) without time zone,
    frozen boolean,
    frozen_reason character varying(300),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    disputed_minor bigint
);

CREATE TABLE balances.host_earnings (
    id uuid NOT NULL,
    host_id uuid NOT NULL,
    booking_id uuid NOT NULL,
    trip_payment_id uuid,
    listing_id uuid,
    car_name character varying(200),
    trip_start date,
    trip_end date,
    currency character varying(3) NOT NULL,
    gross_minor bigint NOT NULL,
    fee_minor bigint NOT NULL,
    net_minor bigint NOT NULL,
    fee_policy_version integer NOT NULL,
    fee_basis_points integer NOT NULL,
    refunded_gross_minor bigint DEFAULT 0 NOT NULL,
    refunded_fee_minor bigint DEFAULT 0 NOT NULL,
    refunded_net_minor bigint DEFAULT 0 NOT NULL,
    status character varying(20) NOT NULL,
    charged_at timestamp(6) without time zone NOT NULL,
    settled_at timestamp(6) without time zone,
    release_on timestamp(6) without time zone,
    released_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    source_charge_ref character varying(255),
    paid_out_at timestamp(6) without time zone,
    open_disputes integer DEFAULT 0 NOT NULL,
    kind character varying(10) DEFAULT 'TRIP'::character varying NOT NULL,
    claim_id uuid,
    CONSTRAINT host_earnings_check CHECK ((gross_minor = (fee_minor + net_minor))),
    CONSTRAINT host_earnings_check1 CHECK ((refunded_gross_minor = (refunded_fee_minor + refunded_net_minor))),
    CONSTRAINT host_earnings_check2 CHECK (((refunded_gross_minor >= 0) AND (refunded_gross_minor <= gross_minor))),
    CONSTRAINT host_earnings_check3 CHECK (((refunded_fee_minor >= 0) AND (refunded_fee_minor <= fee_minor))),
    CONSTRAINT host_earnings_check4 CHECK (((refunded_net_minor >= 0) AND (refunded_net_minor <= net_minor))),
    CONSTRAINT host_earnings_fee_basis_points_check CHECK (((fee_basis_points >= 0) AND (fee_basis_points <= 10000))),
    CONSTRAINT host_earnings_fee_minor_check CHECK ((fee_minor >= 0)),
    CONSTRAINT host_earnings_gross_minor_check CHECK ((gross_minor > 0)),
    CONSTRAINT host_earnings_kind_check CHECK (((kind)::text = ANY ((ARRAY['TRIP'::character varying, 'CLAIM'::character varying, 'DEPOSIT'::character varying])::text[]))),
    CONSTRAINT host_earnings_kind_source_check CHECK (((((kind)::text = 'TRIP'::text) AND (trip_payment_id IS NOT NULL) AND (claim_id IS NULL)) OR (((kind)::text = ANY ((ARRAY['CLAIM'::character varying, 'DEPOSIT'::character varying])::text[])) AND (claim_id IS NOT NULL) AND (trip_payment_id IS NULL)))),
    CONSTRAINT host_earnings_net_minor_check CHECK ((net_minor >= 0)),
    CONSTRAINT host_earnings_open_disputes_check CHECK ((open_disputes >= 0)),
    CONSTRAINT host_earnings_status_check CHECK (((status)::text = ANY ((ARRAY['PENDING_TRIP'::character varying, 'IN_DISPUTE_WINDOW'::character varying, 'AVAILABLE'::character varying, 'PAID_OUT'::character varying, 'REVERSED'::character varying])::text[])))
);

CREATE TABLE balances.host_earnings_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    host_id uuid,
    booking_id uuid,
    trip_payment_id uuid,
    listing_id uuid,
    car_name character varying(200),
    trip_start date,
    trip_end date,
    currency character varying(3),
    gross_minor bigint,
    fee_minor bigint,
    net_minor bigint,
    fee_policy_version integer,
    fee_basis_points integer,
    refunded_gross_minor bigint,
    refunded_fee_minor bigint,
    refunded_net_minor bigint,
    status character varying(20),
    charged_at timestamp(6) without time zone,
    settled_at timestamp(6) without time zone,
    release_on timestamp(6) without time zone,
    released_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    source_charge_ref character varying(255),
    paid_out_at timestamp(6) without time zone,
    open_disputes integer,
    kind character varying(10),
    claim_id uuid
);

CREATE TABLE balances.journal_entries (
    id uuid NOT NULL,
    idempotency_key character varying(120) NOT NULL,
    type character varying(30) NOT NULL,
    occurred_at timestamp(6) without time zone NOT NULL,
    currency character varying(3) NOT NULL,
    host_id uuid,
    booking_id uuid,
    trip_payment_id uuid,
    refund_id uuid,
    earning_id uuid,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    payout_id uuid,
    provider_ref character varying(255),
    CONSTRAINT journal_entries_deleted_check CHECK ((deleted = false)),
    CONSTRAINT journal_entries_type_check CHECK (((type)::text = ANY ((ARRAY['TRIP_CHARGED'::character varying, 'EARNING_RELEASED'::character varying, 'TRIP_REFUNDED'::character varying, 'PAYOUT_SENT'::character varying, 'DISPUTE_OPENED'::character varying, 'DISPUTE_WON'::character varying, 'DISPUTE_LOST'::character varying, 'PROVIDER_FEE'::character varying, 'GOODWILL_REFUNDED'::character varying, 'CLAIM_PAID'::character varying, 'CLAIM_COVERED'::character varying, 'CLAIM_RECOVERED'::character varying, 'DEPOSIT_CAPTURED'::character varying, 'DEPOSIT_APPLIED'::character varying, 'DEPOSIT_REFUNDED'::character varying, 'ADJUSTMENT'::character varying])::text[])))
);

CREATE TABLE balances.payout_accounts (
    host_id uuid NOT NULL,
    provider_ref character varying(255) NOT NULL,
    status character varying(20) NOT NULL,
    requirements_due integer DEFAULT 0 NOT NULL,
    opened_at timestamp(6) without time zone NOT NULL,
    ready_since timestamp(6) without time zone,
    checked_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT payout_accounts_requirements_due_check CHECK ((requirements_due >= 0)),
    CONSTRAINT payout_accounts_status_check CHECK (((status)::text = ANY ((ARRAY['ONBOARDING'::character varying, 'READY'::character varying, 'RESTRICTED'::character varying])::text[])))
);

CREATE TABLE balances.payout_accounts_aud (
    rev bigint NOT NULL,
    revtype smallint,
    host_id uuid NOT NULL,
    provider_ref character varying(255),
    status character varying(20),
    requirements_due integer,
    opened_at timestamp(6) without time zone,
    ready_since timestamp(6) without time zone,
    checked_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE balances.payout_hosts (
    host_id uuid NOT NULL,
    email character varying(254) NOT NULL,
    email_as_of timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE balances.payout_hosts_aud (
    rev bigint NOT NULL,
    revtype smallint,
    host_id uuid NOT NULL,
    email character varying(254),
    email_as_of timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE balances.payouts (
    id uuid NOT NULL,
    host_id uuid NOT NULL,
    earning_id uuid NOT NULL,
    booking_id uuid NOT NULL,
    amount_minor bigint NOT NULL,
    currency character varying(3) NOT NULL,
    destination_ref character varying(255),
    source_ref character varying(255),
    status character varying(20) NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    transfer_ref character varying(255),
    requested_at timestamp(6) without time zone NOT NULL,
    sent_at timestamp(6) without time zone,
    failed_at timestamp(6) without time zone,
    failure_reason character varying(300),
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT payouts_amount_minor_check CHECK ((amount_minor >= 0)),
    CONSTRAINT payouts_attempts_check CHECK ((attempts >= 0)),
    CONSTRAINT payouts_check CHECK ((((status)::text = 'OFFSET'::text) = (amount_minor = 0))),
    CONSTRAINT payouts_check1 CHECK ((((status)::text = 'OFFSET'::text) OR (destination_ref IS NOT NULL))),
    CONSTRAINT payouts_check2 CHECK ((((status)::text <> 'SENT'::text) OR (transfer_ref IS NOT NULL))),
    CONSTRAINT payouts_status_check CHECK (((status)::text = ANY ((ARRAY['REQUESTED'::character varying, 'SENT'::character varying, 'FAILED'::character varying, 'OFFSET'::character varying])::text[])))
);

CREATE TABLE balances.payouts_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    host_id uuid,
    earning_id uuid,
    booking_id uuid,
    amount_minor bigint,
    currency character varying(3),
    destination_ref character varying(255),
    source_ref character varying(255),
    status character varying(20),
    attempts integer,
    transfer_ref character varying(255),
    requested_at timestamp(6) without time zone,
    sent_at timestamp(6) without time zone,
    failed_at timestamp(6) without time zone,
    failure_reason character varying(300),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE balances.postings (
    entry_id uuid NOT NULL,
    line integer NOT NULL,
    account character varying(60) NOT NULL,
    amount_minor bigint NOT NULL,
    CONSTRAINT postings_amount_minor_check CHECK ((amount_minor <> 0)),
    CONSTRAINT postings_line_check CHECK ((line >= 0))
);

CREATE TABLE balances.processed_gateway_events (
    id character varying(255) NOT NULL,
    type character varying(100) NOT NULL,
    received_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE balances.processed_gateway_events_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id character varying(255) NOT NULL,
    type character varying(100),
    received_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE balances.provider_transactions (
    id character varying(255) NOT NULL,
    source character varying(255),
    category character varying(60) NOT NULL,
    amount_minor bigint NOT NULL,
    fee_minor bigint NOT NULL,
    currency character varying(3) NOT NULL,
    occurred_at timestamp(6) without time zone NOT NULL,
    imported_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE balances.provider_transactions_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id character varying(255) NOT NULL,
    source character varying(255),
    category character varying(60),
    amount_minor bigint,
    fee_minor bigint,
    currency character varying(3),
    occurred_at timestamp(6) without time zone,
    imported_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE balances.reconciliation_issues (
    run_id uuid NOT NULL,
    line integer NOT NULL,
    kind character varying(30) NOT NULL,
    reference character varying(255) NOT NULL,
    expected_minor bigint NOT NULL,
    actual_minor bigint NOT NULL,
    currency character varying(3),
    detail character varying(500),
    CONSTRAINT reconciliation_issues_kind_check CHECK (((kind)::text = ANY ((ARRAY['BALANCE_REBUILT'::character varying, 'NOT_IN_LEDGER'::character varying, 'AMOUNT_MISMATCH'::character varying, 'NOT_AT_PROVIDER'::character varying])::text[]))),
    CONSTRAINT reconciliation_issues_line_check CHECK ((line >= 0))
);

CREATE TABLE balances.reconciliation_runs (
    id uuid NOT NULL,
    window_from timestamp(6) without time zone NOT NULL,
    window_to timestamp(6) without time zone NOT NULL,
    provider character varying(20) NOT NULL,
    started_at timestamp(6) without time zone NOT NULL,
    finished_at timestamp(6) without time zone,
    balances_checked integer DEFAULT 0 NOT NULL,
    transactions_imported integer DEFAULT 0 NOT NULL,
    fees_booked integer DEFAULT 0 NOT NULL,
    objects_matched integer DEFAULT 0 NOT NULL,
    issues_dropped integer DEFAULT 0 NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT reconciliation_runs_check CHECK ((window_from < window_to))
);

CREATE TABLE balances.reconciliation_runs_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    window_from timestamp(6) without time zone,
    window_to timestamp(6) without time zone,
    provider character varying(20),
    started_at timestamp(6) without time zone,
    finished_at timestamp(6) without time zone,
    balances_checked integer,
    transactions_imported integer,
    fees_booked integer,
    objects_matched integer,
    issues_dropped integer,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

ALTER TABLE ONLY balances.host_balances_aud
    ADD CONSTRAINT host_balances_aud_pkey PRIMARY KEY (rev, host_id, currency);

ALTER TABLE ONLY balances.host_balances
    ADD CONSTRAINT host_balances_pkey PRIMARY KEY (host_id, currency);

ALTER TABLE ONLY balances.host_earnings_aud
    ADD CONSTRAINT host_earnings_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY balances.host_earnings
    ADD CONSTRAINT host_earnings_pkey PRIMARY KEY (id);

ALTER TABLE ONLY balances.journal_entries
    ADD CONSTRAINT journal_entries_idempotency_key_key UNIQUE (idempotency_key);

ALTER TABLE ONLY balances.journal_entries
    ADD CONSTRAINT journal_entries_pkey PRIMARY KEY (id);

ALTER TABLE ONLY balances.payout_accounts_aud
    ADD CONSTRAINT payout_accounts_aud_pkey PRIMARY KEY (rev, host_id);

ALTER TABLE ONLY balances.payout_accounts
    ADD CONSTRAINT payout_accounts_pkey PRIMARY KEY (host_id);

ALTER TABLE ONLY balances.payout_accounts
    ADD CONSTRAINT payout_accounts_provider_ref_key UNIQUE (provider_ref);

ALTER TABLE ONLY balances.payout_hosts_aud
    ADD CONSTRAINT payout_hosts_aud_pkey PRIMARY KEY (rev, host_id);

ALTER TABLE ONLY balances.payout_hosts
    ADD CONSTRAINT payout_hosts_pkey PRIMARY KEY (host_id);

ALTER TABLE ONLY balances.payouts_aud
    ADD CONSTRAINT payouts_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY balances.payouts
    ADD CONSTRAINT payouts_earning_id_key UNIQUE (earning_id);

ALTER TABLE ONLY balances.payouts
    ADD CONSTRAINT payouts_pkey PRIMARY KEY (id);

ALTER TABLE ONLY balances.payouts
    ADD CONSTRAINT payouts_transfer_ref_key UNIQUE (transfer_ref);

ALTER TABLE ONLY balances.postings
    ADD CONSTRAINT postings_pkey PRIMARY KEY (entry_id, line);

ALTER TABLE ONLY balances.processed_gateway_events_aud
    ADD CONSTRAINT processed_gateway_events_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY balances.processed_gateway_events
    ADD CONSTRAINT processed_gateway_events_pkey PRIMARY KEY (id);

ALTER TABLE ONLY balances.provider_transactions_aud
    ADD CONSTRAINT provider_transactions_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY balances.provider_transactions
    ADD CONSTRAINT provider_transactions_pkey PRIMARY KEY (id);

ALTER TABLE ONLY balances.reconciliation_issues
    ADD CONSTRAINT reconciliation_issues_pkey PRIMARY KEY (run_id, line);

ALTER TABLE ONLY balances.reconciliation_runs_aud
    ADD CONSTRAINT reconciliation_runs_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY balances.reconciliation_runs
    ADD CONSTRAINT reconciliation_runs_pkey PRIMARY KEY (id);

CREATE UNIQUE INDEX host_earnings_claim_uq ON balances.host_earnings USING btree (claim_id, kind) WHERE (claim_id IS NOT NULL);

CREATE INDEX host_earnings_due_idx ON balances.host_earnings USING btree (release_on) WHERE ((status)::text = 'IN_DISPUTE_WINDOW'::text);

CREATE INDEX host_earnings_host_idx ON balances.host_earnings USING btree (host_id, charged_at DESC);

CREATE UNIQUE INDEX host_earnings_trip_booking_uq ON balances.host_earnings USING btree (booking_id) WHERE ((kind)::text = 'TRIP'::text);

CREATE UNIQUE INDEX host_earnings_trip_payment_uq ON balances.host_earnings USING btree (trip_payment_id) WHERE (trip_payment_id IS NOT NULL);

CREATE INDEX journal_entries_booking_idx ON balances.journal_entries USING btree (booking_id);

CREATE INDEX journal_entries_host_idx ON balances.journal_entries USING btree (host_id, occurred_at);

CREATE UNIQUE INDEX journal_entries_one_payout_uq ON balances.journal_entries USING btree (payout_id) WHERE (payout_id IS NOT NULL);

CREATE INDEX journal_entries_provider_ref_idx ON balances.journal_entries USING btree (provider_ref) WHERE (provider_ref IS NOT NULL);

CREATE INDEX payouts_host_idx ON balances.payouts USING btree (host_id, requested_at DESC);

CREATE INDEX payouts_open_idx ON balances.payouts USING btree (host_id) WHERE ((status)::text = ANY ((ARRAY['REQUESTED'::character varying, 'FAILED'::character varying])::text[]));

CREATE INDEX postings_account_idx ON balances.postings USING btree (account);

CREATE INDEX provider_transactions_occurred_idx ON balances.provider_transactions USING btree (occurred_at);

CREATE INDEX provider_transactions_source_idx ON balances.provider_transactions USING btree (source) WHERE (source IS NOT NULL);

CREATE INDEX reconciliation_runs_window_idx ON balances.reconciliation_runs USING btree (window_to DESC) WHERE (finished_at IS NOT NULL);

CREATE TRIGGER journal_entries_append_only BEFORE DELETE OR UPDATE ON balances.journal_entries FOR EACH ROW EXECUTE FUNCTION balances.refuse_ledger_change();

CREATE CONSTRAINT TRIGGER journal_entries_balanced AFTER INSERT ON balances.journal_entries DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION balances.check_entry_balanced();

CREATE TRIGGER journal_entries_no_truncate BEFORE TRUNCATE ON balances.journal_entries FOR EACH STATEMENT EXECUTE FUNCTION balances.refuse_ledger_change();

CREATE TRIGGER postings_append_only BEFORE DELETE OR UPDATE ON balances.postings FOR EACH ROW EXECUTE FUNCTION balances.refuse_ledger_change();

CREATE TRIGGER postings_no_truncate BEFORE TRUNCATE ON balances.postings FOR EACH STATEMENT EXECUTE FUNCTION balances.refuse_ledger_change();

ALTER TABLE ONLY balances.host_balances_aud
    ADD CONSTRAINT host_balances_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY balances.host_earnings_aud
    ADD CONSTRAINT host_earnings_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY balances.payout_accounts_aud
    ADD CONSTRAINT payout_accounts_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY balances.payout_hosts_aud
    ADD CONSTRAINT payout_hosts_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY balances.payouts_aud
    ADD CONSTRAINT payouts_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY balances.payouts
    ADD CONSTRAINT payouts_earning_id_fkey FOREIGN KEY (earning_id) REFERENCES balances.host_earnings(id);

ALTER TABLE ONLY balances.postings
    ADD CONSTRAINT postings_entry_id_fkey FOREIGN KEY (entry_id) REFERENCES balances.journal_entries(id);

ALTER TABLE ONLY balances.processed_gateway_events_aud
    ADD CONSTRAINT processed_gateway_events_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY balances.provider_transactions_aud
    ADD CONSTRAINT provider_transactions_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY balances.reconciliation_issues
    ADD CONSTRAINT reconciliation_issues_run_id_fkey FOREIGN KEY (run_id) REFERENCES balances.reconciliation_runs(id);

ALTER TABLE ONLY balances.reconciliation_runs_aud
    ADD CONSTRAINT reconciliation_runs_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
