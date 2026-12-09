-- Module payments: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole payments schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA payments;

CREATE TABLE payments.claim_charges (
    id uuid NOT NULL,
    renter_id uuid NOT NULL,
    host_id uuid NOT NULL,
    booking_id uuid NOT NULL,
    car_name character varying(200),
    amount_minor bigint NOT NULL,
    currency character varying(3) NOT NULL,
    status character varying(20) NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    card_id uuid,
    card_brand character varying(30),
    card_last4 character varying(4),
    intent_ref character varying(255),
    charge_ref character varying(255),
    last_failure character varying(300),
    due_since timestamp(6) without time zone NOT NULL,
    paid_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    auto_charge_allowed boolean DEFAULT false NOT NULL,
    auto_charge_card_id uuid,
    reminded_at timestamp(6) without time zone,
    overdue_at timestamp(6) without time zone,
    auto_attempts integer DEFAULT 0 NOT NULL,
    next_auto_charge_at timestamp(6) without time zone,
    last_attempt_automatic boolean DEFAULT false NOT NULL,
    escalated_at timestamp(6) without time zone,
    covered_at timestamp(6) without time zone,
    deposit_minor bigint DEFAULT 0 NOT NULL,
    CONSTRAINT claim_charges_amount_minor_check CHECK ((amount_minor > 0)),
    CONSTRAINT claim_charges_attempts_check CHECK ((attempts >= 0)),
    CONSTRAINT claim_charges_auto_attempts_check CHECK ((auto_attempts >= 0)),
    CONSTRAINT claim_charges_check CHECK (((deposit_minor >= 0) AND (deposit_minor <= amount_minor))),
    CONSTRAINT claim_charges_status_check CHECK (((status)::text = ANY ((ARRAY['DUE'::character varying, 'PAYING'::character varying, 'ACTION_REQUIRED'::character varying, 'PROCESSING'::character varying, 'PAID'::character varying])::text[])))
);

CREATE TABLE payments.claim_charges_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    renter_id uuid,
    host_id uuid,
    booking_id uuid,
    car_name character varying(200),
    amount_minor bigint,
    currency character varying(3),
    status character varying(20),
    attempts integer,
    card_id uuid,
    card_brand character varying(30),
    card_last4 character varying(4),
    intent_ref character varying(255),
    charge_ref character varying(255),
    last_failure character varying(300),
    due_since timestamp(6) without time zone,
    paid_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    auto_charge_allowed boolean,
    auto_charge_card_id uuid,
    reminded_at timestamp(6) without time zone,
    overdue_at timestamp(6) without time zone,
    auto_attempts integer,
    next_auto_charge_at timestamp(6) without time zone,
    last_attempt_automatic boolean,
    escalated_at timestamp(6) without time zone,
    covered_at timestamp(6) without time zone,
    deposit_minor bigint
);

CREATE TABLE payments.disputes (
    id uuid NOT NULL,
    trip_payment_id uuid NOT NULL,
    gateway_ref character varying(255) NOT NULL,
    amount_minor bigint NOT NULL,
    reason character varying(60),
    status character varying(10) NOT NULL,
    opened_at timestamp(6) without time zone NOT NULL,
    respond_by timestamp(6) without time zone,
    closed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT disputes_amount_minor_check CHECK ((amount_minor > 0)),
    CONSTRAINT disputes_check CHECK ((((status)::text = 'OPEN'::text) = (closed_at IS NULL))),
    CONSTRAINT disputes_status_check CHECK (((status)::text = ANY ((ARRAY['OPEN'::character varying, 'WON'::character varying, 'LOST'::character varying])::text[])))
);

CREATE TABLE payments.disputes_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    trip_payment_id uuid,
    gateway_ref character varying(255),
    amount_minor bigint,
    reason character varying(60),
    status character varying(10),
    opened_at timestamp(6) without time zone,
    respond_by timestamp(6) without time zone,
    closed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE payments.payment_profiles (
    id uuid NOT NULL,
    payer_ref character varying(255) NOT NULL,
    setup_window_started_at timestamp(6) without time zone,
    setups_in_window integer DEFAULT 0 NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    payment_window_started_at timestamp(6) without time zone,
    payments_in_window integer DEFAULT 0 NOT NULL,
    CONSTRAINT payment_profiles_payments_in_window_check CHECK ((payments_in_window >= 0)),
    CONSTRAINT payment_profiles_setups_in_window_check CHECK ((setups_in_window >= 0))
);

CREATE TABLE payments.payment_profiles_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    payer_ref character varying(255),
    setup_window_started_at timestamp(6) without time zone,
    setups_in_window integer,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    payment_window_started_at timestamp(6) without time zone,
    payments_in_window integer
);

CREATE TABLE payments.processed_gateway_events (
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

CREATE TABLE payments.processed_gateway_events_aud (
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

CREATE TABLE payments.refunds (
    id uuid NOT NULL,
    trip_payment_id uuid NOT NULL,
    amount_minor bigint NOT NULL,
    reason character varying(30) NOT NULL,
    status character varying(20) NOT NULL,
    gateway_ref character varying(255),
    requested_at timestamp(6) without time zone NOT NULL,
    completed_at timestamp(6) without time zone,
    failure_reason character varying(300),
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    requested_by uuid,
    note character varying(500),
    case_id uuid,
    CONSTRAINT refunds_amount_minor_check CHECK ((amount_minor > 0)),
    CONSTRAINT refunds_goodwill_check CHECK ((((reason)::text <> 'GOODWILL'::text) OR ((requested_by IS NOT NULL) AND (note IS NOT NULL)))),
    CONSTRAINT refunds_status_check CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'SUCCEEDED'::character varying, 'FAILED'::character varying])::text[])))
);

CREATE TABLE payments.refunds_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    trip_payment_id uuid,
    amount_minor bigint,
    reason character varying(30),
    status character varying(20),
    gateway_ref character varying(255),
    requested_at timestamp(6) without time zone,
    completed_at timestamp(6) without time zone,
    failure_reason character varying(300),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    requested_by uuid,
    note character varying(500),
    case_id uuid
);

CREATE TABLE payments.saved_cards (
    id uuid NOT NULL,
    renter_id uuid NOT NULL,
    gateway_ref character varying(255) NOT NULL,
    brand character varying(30) NOT NULL,
    last4 character varying(4) NOT NULL,
    exp_month integer NOT NULL,
    exp_year integer NOT NULL,
    fingerprint character varying(100) NOT NULL,
    holder_name character varying(100),
    default_card boolean DEFAULT false NOT NULL,
    added_at timestamp(6) without time zone NOT NULL,
    removed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT saved_cards_exp_month_check CHECK (((exp_month >= 1) AND (exp_month <= 12))),
    CONSTRAINT saved_cards_last4_check CHECK (((last4)::text ~ '^[0-9]{4}$'::text))
);

CREATE TABLE payments.saved_cards_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    renter_id uuid,
    gateway_ref character varying(255),
    brand character varying(30),
    last4 character varying(4),
    exp_month integer,
    exp_year integer,
    fingerprint character varying(100),
    holder_name character varying(100),
    default_card boolean,
    added_at timestamp(6) without time zone,
    removed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE payments.security_deposits (
    id uuid NOT NULL,
    renter_id uuid NOT NULL,
    host_id uuid NOT NULL,
    car_name character varying(200),
    amount_minor bigint NOT NULL,
    currency character varying(3) NOT NULL,
    pick_up_date date NOT NULL,
    status character varying(20) NOT NULL,
    renewal_allowed boolean DEFAULT false NOT NULL,
    card_id uuid,
    card_brand character varying(30),
    card_last4 character varying(4),
    attempts integer DEFAULT 0 NOT NULL,
    attempt_in_flight boolean DEFAULT false NOT NULL,
    last_attempt_automatic boolean DEFAULT false NOT NULL,
    attempt_ref character varying(255),
    hold_ref character varying(255),
    hold_expires_at timestamp(6) without time zone,
    held_at timestamp(6) without time zone,
    renewal_failed_at timestamp(6) without time zone,
    release_pending_ref character varying(255),
    last_failure character varying(300),
    trip_ended_at timestamp(6) without time zone,
    release_at timestamp(6) without time zone,
    claim_id uuid,
    claimed_minor bigint DEFAULT 0 NOT NULL,
    claim_owed_minor bigint,
    capture_minor bigint DEFAULT 0 NOT NULL,
    charge_ref character varying(255),
    captured_minor bigint DEFAULT 0 NOT NULL,
    applied_minor bigint DEFAULT 0 NOT NULL,
    refund_due_minor bigint DEFAULT 0 NOT NULL,
    refund_ref character varying(255),
    refund_status character varying(20),
    refunded_minor bigint DEFAULT 0 NOT NULL,
    closed_at timestamp(6) without time zone,
    done boolean DEFAULT false NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT security_deposits_amount_minor_check CHECK ((amount_minor > 0)),
    CONSTRAINT security_deposits_applied_minor_check CHECK ((applied_minor >= 0)),
    CONSTRAINT security_deposits_attempts_check CHECK ((attempts >= 0)),
    CONSTRAINT security_deposits_captured_minor_check CHECK ((captured_minor >= 0)),
    CONSTRAINT security_deposits_check CHECK (((applied_minor + refund_due_minor) <= captured_minor)),
    CONSTRAINT security_deposits_refund_due_minor_check CHECK ((refund_due_minor >= 0)),
    CONSTRAINT security_deposits_refunded_minor_check CHECK ((refunded_minor >= 0)),
    CONSTRAINT security_deposits_status_check CHECK (((status)::text = ANY ((ARRAY['AWAITING_HOLD'::character varying, 'ACTION_REQUIRED'::character varying, 'HELD'::character varying, 'CAPTURING'::character varying, 'CHARGED'::character varying, 'APPLIED'::character varying, 'RELEASED'::character varying, 'LAPSED'::character varying, 'CANCELLED'::character varying])::text[])))
);

CREATE TABLE payments.security_deposits_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    renter_id uuid,
    host_id uuid,
    car_name character varying(200),
    amount_minor bigint,
    currency character varying(3),
    pick_up_date date,
    status character varying(20),
    renewal_allowed boolean,
    card_id uuid,
    card_brand character varying(30),
    card_last4 character varying(4),
    attempts integer,
    attempt_in_flight boolean,
    last_attempt_automatic boolean,
    attempt_ref character varying(255),
    hold_ref character varying(255),
    hold_expires_at timestamp(6) without time zone,
    held_at timestamp(6) without time zone,
    renewal_failed_at timestamp(6) without time zone,
    release_pending_ref character varying(255),
    last_failure character varying(300),
    trip_ended_at timestamp(6) without time zone,
    release_at timestamp(6) without time zone,
    claim_id uuid,
    claimed_minor bigint,
    claim_owed_minor bigint,
    capture_minor bigint,
    charge_ref character varying(255),
    captured_minor bigint,
    applied_minor bigint,
    refund_due_minor bigint,
    refund_ref character varying(255),
    refund_status character varying(20),
    refunded_minor bigint,
    closed_at timestamp(6) without time zone,
    done boolean,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE payments.trip_payments (
    id uuid NOT NULL,
    renter_id uuid NOT NULL,
    listing_id uuid NOT NULL,
    host_id uuid NOT NULL,
    start_date date NOT NULL,
    end_date date NOT NULL,
    car_name character varying(200),
    amount_minor bigint NOT NULL,
    currency character varying(3) NOT NULL,
    card_id uuid NOT NULL,
    card_brand character varying(30) NOT NULL,
    card_last4 character varying(4) NOT NULL,
    hold_ref character varying(255),
    status character varying(20) NOT NULL,
    booking_id uuid,
    started_at timestamp(6) without time zone NOT NULL,
    authorized_at timestamp(6) without time zone,
    expires_at timestamp(6) without time zone,
    captured_at timestamp(6) without time zone,
    voided_at timestamp(6) without time zone,
    void_reason character varying(30),
    failed_at timestamp(6) without time zone,
    failure_reason character varying(300),
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    refund_policy_version integer DEFAULT 1 NOT NULL,
    refunded_minor bigint DEFAULT 0 NOT NULL,
    charge_ref character varying(255),
    delivery_fee_minor bigint DEFAULT 0 NOT NULL,
    delivery_airport_code character varying(3),
    delivery_address character varying(300),
    delivery_latitude double precision,
    delivery_longitude double precision,
    claim_terms_version integer,
    claim_terms_accepted_at timestamp(6) without time zone,
    CONSTRAINT trip_payments_amount_minor_check CHECK ((amount_minor > 0)),
    CONSTRAINT trip_payments_check CHECK ((end_date > start_date)),
    CONSTRAINT trip_payments_delivery_fee_minor_check CHECK ((delivery_fee_minor >= 0)),
    CONSTRAINT trip_payments_refunded_check CHECK (((refunded_minor >= 0) AND (refunded_minor <= amount_minor))),
    CONSTRAINT trip_payments_status_check CHECK (((status)::text = ANY ((ARRAY['AUTHORIZING'::character varying, 'ACTION_REQUIRED'::character varying, 'AUTHORIZED'::character varying, 'CAPTURED'::character varying, 'PARTLY_REFUNDED'::character varying, 'REFUNDED'::character varying, 'VOIDED'::character varying, 'FAILED'::character varying])::text[])))
);

CREATE TABLE payments.trip_payments_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    renter_id uuid,
    listing_id uuid,
    host_id uuid,
    start_date date,
    end_date date,
    car_name character varying(200),
    amount_minor bigint,
    currency character varying(3),
    card_id uuid,
    card_brand character varying(30),
    card_last4 character varying(4),
    hold_ref character varying(255),
    status character varying(20),
    booking_id uuid,
    started_at timestamp(6) without time zone,
    authorized_at timestamp(6) without time zone,
    expires_at timestamp(6) without time zone,
    captured_at timestamp(6) without time zone,
    voided_at timestamp(6) without time zone,
    void_reason character varying(30),
    failed_at timestamp(6) without time zone,
    failure_reason character varying(300),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    refund_policy_version integer,
    refunded_minor bigint,
    charge_ref character varying(255),
    delivery_fee_minor bigint,
    delivery_airport_code character varying(3),
    delivery_address character varying(300),
    delivery_latitude double precision,
    delivery_longitude double precision,
    claim_terms_version integer,
    claim_terms_accepted_at timestamp(6) without time zone
);

ALTER TABLE ONLY payments.claim_charges_aud
    ADD CONSTRAINT claim_charges_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY payments.claim_charges
    ADD CONSTRAINT claim_charges_pkey PRIMARY KEY (id);

ALTER TABLE ONLY payments.disputes_aud
    ADD CONSTRAINT disputes_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY payments.disputes
    ADD CONSTRAINT disputes_gateway_ref_key UNIQUE (gateway_ref);

ALTER TABLE ONLY payments.disputes
    ADD CONSTRAINT disputes_pkey PRIMARY KEY (id);

ALTER TABLE ONLY payments.payment_profiles_aud
    ADD CONSTRAINT payment_profiles_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY payments.payment_profiles
    ADD CONSTRAINT payment_profiles_payer_ref_key UNIQUE (payer_ref);

ALTER TABLE ONLY payments.payment_profiles
    ADD CONSTRAINT payment_profiles_pkey PRIMARY KEY (id);

ALTER TABLE ONLY payments.processed_gateway_events_aud
    ADD CONSTRAINT processed_gateway_events_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY payments.processed_gateway_events
    ADD CONSTRAINT processed_gateway_events_pkey PRIMARY KEY (id);

ALTER TABLE ONLY payments.refunds_aud
    ADD CONSTRAINT refunds_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY payments.refunds
    ADD CONSTRAINT refunds_gateway_ref_key UNIQUE (gateway_ref);

ALTER TABLE ONLY payments.refunds
    ADD CONSTRAINT refunds_pkey PRIMARY KEY (id);

ALTER TABLE ONLY payments.saved_cards_aud
    ADD CONSTRAINT saved_cards_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY payments.saved_cards
    ADD CONSTRAINT saved_cards_gateway_ref_key UNIQUE (gateway_ref);

ALTER TABLE ONLY payments.saved_cards
    ADD CONSTRAINT saved_cards_one_default EXCLUDE USING btree (renter_id WITH =) WHERE ((default_card AND (removed_at IS NULL) AND (deleted = false))) DEFERRABLE INITIALLY DEFERRED;

ALTER TABLE ONLY payments.saved_cards
    ADD CONSTRAINT saved_cards_pkey PRIMARY KEY (id);

ALTER TABLE ONLY payments.security_deposits_aud
    ADD CONSTRAINT security_deposits_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY payments.security_deposits
    ADD CONSTRAINT security_deposits_pkey PRIMARY KEY (id);

ALTER TABLE ONLY payments.trip_payments_aud
    ADD CONSTRAINT trip_payments_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY payments.trip_payments
    ADD CONSTRAINT trip_payments_booking_id_key UNIQUE (booking_id);

ALTER TABLE ONLY payments.trip_payments
    ADD CONSTRAINT trip_payments_hold_ref_key UNIQUE (hold_ref);

ALTER TABLE ONLY payments.trip_payments
    ADD CONSTRAINT trip_payments_pkey PRIMARY KEY (id);

CREATE UNIQUE INDEX claim_charges_intent_unique ON payments.claim_charges USING btree (intent_ref) WHERE (intent_ref IS NOT NULL);

CREATE INDEX claim_charges_renter_idx ON payments.claim_charges USING btree (renter_id, due_since DESC);

CREATE INDEX claim_charges_unpaid_idx ON payments.claim_charges USING btree (status) WHERE ((status)::text <> 'PAID'::text);

CREATE INDEX disputes_open_idx ON payments.disputes USING btree (opened_at) WHERE ((status)::text = 'OPEN'::text);

CREATE INDEX disputes_trip_payment_idx ON payments.disputes USING btree (trip_payment_id);

CREATE UNIQUE INDEX refunds_one_cancellation_uq ON payments.refunds USING btree (trip_payment_id) WHERE (((reason)::text = 'BOOKING_CANCELLED'::text) AND (deleted = false));

CREATE UNIQUE INDEX refunds_one_early_return_uq ON payments.refunds USING btree (trip_payment_id) WHERE (((reason)::text = 'EARLY_RETURN'::text) AND (deleted = false));

CREATE INDEX refunds_pending_idx ON payments.refunds USING btree (requested_at) WHERE ((status)::text = 'PENDING'::text);

CREATE INDEX refunds_trip_payment_idx ON payments.refunds USING btree (trip_payment_id);

CREATE UNIQUE INDEX saved_cards_active_fingerprint_uq ON payments.saved_cards USING btree (renter_id, fingerprint) WHERE ((removed_at IS NULL) AND (deleted = false));

CREATE INDEX saved_cards_renter_idx ON payments.saved_cards USING btree (renter_id);

CREATE UNIQUE INDEX security_deposits_attempt_unique ON payments.security_deposits USING btree (attempt_ref) WHERE (attempt_ref IS NOT NULL);

CREATE INDEX security_deposits_claim_idx ON payments.security_deposits USING btree (claim_id) WHERE (claim_id IS NOT NULL);

CREATE UNIQUE INDEX security_deposits_hold_unique ON payments.security_deposits USING btree (hold_ref) WHERE (hold_ref IS NOT NULL);

CREATE INDEX security_deposits_open_idx ON payments.security_deposits USING btree (id) WHERE ((done = false) AND (deleted = false));

CREATE UNIQUE INDEX security_deposits_refund_unique ON payments.security_deposits USING btree (refund_ref) WHERE (refund_ref IS NOT NULL);

CREATE INDEX trip_payments_charge_idx ON payments.trip_payments USING btree (charge_ref);

CREATE INDEX trip_payments_renter_idx ON payments.trip_payments USING btree (renter_id, started_at DESC);

CREATE INDEX trip_payments_unlinked_idx ON payments.trip_payments USING btree (started_at) WHERE ((booking_id IS NULL) AND ((status)::text = ANY ((ARRAY['AUTHORIZING'::character varying, 'ACTION_REQUIRED'::character varying, 'AUTHORIZED'::character varying])::text[])));

ALTER TABLE ONLY payments.claim_charges_aud
    ADD CONSTRAINT claim_charges_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY payments.disputes_aud
    ADD CONSTRAINT disputes_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY payments.disputes
    ADD CONSTRAINT disputes_trip_payment_id_fkey FOREIGN KEY (trip_payment_id) REFERENCES payments.trip_payments(id);

ALTER TABLE ONLY payments.payment_profiles_aud
    ADD CONSTRAINT payment_profiles_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY payments.processed_gateway_events_aud
    ADD CONSTRAINT processed_gateway_events_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY payments.refunds_aud
    ADD CONSTRAINT refunds_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY payments.refunds
    ADD CONSTRAINT refunds_trip_payment_id_fkey FOREIGN KEY (trip_payment_id) REFERENCES payments.trip_payments(id);

ALTER TABLE ONLY payments.saved_cards_aud
    ADD CONSTRAINT saved_cards_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY payments.saved_cards
    ADD CONSTRAINT saved_cards_renter_id_fkey FOREIGN KEY (renter_id) REFERENCES payments.payment_profiles(id);

ALTER TABLE ONLY payments.security_deposits_aud
    ADD CONSTRAINT security_deposits_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY payments.trip_payments_aud
    ADD CONSTRAINT trip_payments_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY payments.trip_payments
    ADD CONSTRAINT trip_payments_card_id_fkey FOREIGN KEY (card_id) REFERENCES payments.saved_cards(id);

ALTER TABLE ONLY payments.trip_payments
    ADD CONSTRAINT trip_payments_renter_id_fkey FOREIGN KEY (renter_id) REFERENCES payments.payment_profiles(id);
