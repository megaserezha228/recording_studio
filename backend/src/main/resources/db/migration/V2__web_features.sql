ALTER TABLE clients ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN uuid UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE;
ALTER TABLE recording_orders
    ADD COLUMN uuid UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    ADD COLUMN code VARCHAR(40) UNIQUE,
    ADD COLUMN deposit_paid BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
UPDATE recording_orders SET code = 'RS-' || id;
ALTER TABLE recording_orders ALTER COLUMN code SET NOT NULL;

CREATE FUNCTION prepare_recording_order() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.code IS NULL THEN NEW.code := 'RS-' || NEW.id; END IF;
    IF TG_OP = 'UPDATE' THEN
        IF NEW.version = OLD.version THEN NEW.version := OLD.version + 1; END IF;
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER recording_order_defaults BEFORE INSERT OR UPDATE ON recording_orders
    FOR EACH ROW EXECUTE FUNCTION prepare_recording_order();

CREATE TABLE studio_user (
    id UUID PRIMARY KEY,
    email VARCHAR(100) NOT NULL UNIQUE,
    display_name VARCHAR(100) NOT NULL,
    password_hash VARCHAR(60) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    must_change BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE studio_role (name VARCHAR(12) PRIMARY KEY);
INSERT INTO studio_role VALUES ('VIEWER'), ('EDITOR'), ('ADMIN');
CREATE TABLE studio_user_role (
    user_id UUID NOT NULL REFERENCES studio_user,
    role VARCHAR(12) NOT NULL REFERENCES studio_role,
    PRIMARY KEY (user_id, role)
);
CREATE TABLE refresh_session (
    id UUID PRIMARY KEY,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    user_id UUID NOT NULL REFERENCES studio_user,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX refresh_session_user ON refresh_session(user_id);
CREATE TABLE order_tag (
    order_id INT NOT NULL REFERENCES recording_orders ON DELETE CASCADE,
    tag VARCHAR(32) NOT NULL,
    PRIMARY KEY (order_id, tag)
);
CREATE TABLE order_note (
    id UUID PRIMARY KEY,
    order_uuid UUID NOT NULL REFERENCES recording_orders(uuid) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES studio_user,
    body VARCHAR(2000) NOT NULL,
    pinned BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX order_note_order ON order_note(order_uuid);
CREATE TABLE audit_event (
    id UUID PRIMARY KEY,
    actor_id UUID REFERENCES studio_user,
    event_type VARCHAR(32) NOT NULL,
    entity_type VARCHAR(32) NOT NULL,
    entity_id UUID,
    description VARCHAR(255) NOT NULL,
    correlation_id VARCHAR(36) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX audit_event_time ON audit_event(occurred_at DESC);
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_available_extensions WHERE name = 'pg_trgm') THEN
        CREATE EXTENSION IF NOT EXISTS pg_trgm;
        CREATE INDEX order_title_search ON recording_orders USING gin (lower(title) gin_trgm_ops);
        CREATE INDEX order_description_search ON recording_orders USING gin (lower(description) gin_trgm_ops);
        CREATE INDEX order_code_search ON recording_orders USING gin (lower(code) gin_trgm_ops);
        CREATE INDEX client_name_search ON clients USING gin (lower(full_name) gin_trgm_ops);
    ELSE
        CREATE INDEX order_title_search ON recording_orders (lower(title) text_pattern_ops);
        CREATE INDEX order_code_search ON recording_orders (lower(code) text_pattern_ops);
        CREATE INDEX client_name_search ON clients (lower(full_name) text_pattern_ops);
    END IF;
END;
$$;
CREATE INDEX order_client ON recording_orders(client_id);
CREATE INDEX order_archive_date ON recording_orders(archived, recording_date, uuid);
CREATE INDEX order_tag_name ON order_tag(tag);
