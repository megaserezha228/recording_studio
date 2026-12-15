ALTER TABLE clients
    ADD COLUMN active boolean NOT NULL DEFAULT true,
    ADD COLUMN uuid uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE;
ALTER TABLE recording_orders
    ADD COLUMN uuid uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    ADD COLUMN code varchar(60),
    ADD COLUMN paid boolean NOT NULL DEFAULT false,
    ADD COLUMN archived boolean NOT NULL DEFAULT false,
    ADD COLUMN version bigint NOT NULL DEFAULT 0;
UPDATE recording_orders SET code = 'REC-' || id;
ALTER TABLE recording_orders ALTER COLUMN code SET NOT NULL;
ALTER TABLE recording_orders ADD UNIQUE(code);
ALTER TABLE recording_orders ALTER COLUMN code SET DEFAULT ('REC-' || gen_random_uuid()::text);

CREATE TABLE order_tags (
    order_uuid uuid REFERENCES recording_orders(uuid) ON DELETE CASCADE,
    tag varchar(40) NOT NULL,
    PRIMARY KEY(order_uuid, tag)
);
CREATE TABLE account_roles (name varchar(12) PRIMARY KEY);
INSERT INTO account_roles VALUES ('VIEWER'), ('EDITOR'), ('ADMIN');
CREATE TABLE accounts (
    id uuid PRIMARY KEY,
    name varchar(100) NOT NULL,
    email varchar(150) UNIQUE NOT NULL CHECK(email = lower(email)),
    role varchar(12) NOT NULL REFERENCES account_roles(name),
    active boolean NOT NULL DEFAULT true,
    password_hash varchar(100) NOT NULL,
    temporary boolean NOT NULL DEFAULT true,
    failures integer NOT NULL DEFAULT 0,
    locked_until timestamptz,
    generation bigint NOT NULL DEFAULT 0
);
CREATE TABLE refresh_sessions (
    digest varchar(64) PRIMARY KEY,
    account_id uuid NOT NULL REFERENCES accounts ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);
CREATE INDEX refresh_account ON refresh_sessions(account_id);
CREATE TABLE order_notes (
    id uuid PRIMARY KEY,
    order_uuid uuid NOT NULL REFERENCES recording_orders(uuid) ON DELETE CASCADE,
    author_id uuid NOT NULL REFERENCES accounts,
    body varchar(2000) NOT NULL,
    pinned boolean NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX notes_order ON order_notes(order_uuid, pinned, created_at);
CREATE TABLE audit_events (
    id uuid PRIMARY KEY,
    actor varchar(150) NOT NULL,
    event varchar(50) NOT NULL,
    entity varchar(50) NOT NULL,
    entity_id uuid,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    description varchar(300) NOT NULL,
    correlation_id uuid NOT NULL
);
CREATE INDEX audit_time ON audit_events(occurred_at);
CREATE INDEX audit_actor ON audit_events(actor);
CREATE INDEX order_client ON recording_orders(client_id);
CREATE INDEX order_status ON recording_orders(archived,status);
CREATE INDEX order_hours ON recording_orders(hours);
CREATE INDEX order_date ON recording_orders(recording_date);
CREATE INDEX tags_search ON order_tags(tag);
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE INDEX order_title_search ON recording_orders USING gin(lower(title) gin_trgm_ops);
CREATE INDEX order_description_search ON recording_orders USING gin(lower(description) gin_trgm_ops);
CREATE TABLE import_previews (
    id uuid PRIMARY KEY,
    account_id uuid NOT NULL REFERENCES accounts,
    content text NOT NULL,
    mode varchar(12) NOT NULL,
    versions text NOT NULL,
    expires_at timestamptz NOT NULL
);
