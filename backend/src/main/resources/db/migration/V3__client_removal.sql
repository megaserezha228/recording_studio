ALTER TABLE clients ADD COLUMN deleted boolean NOT NULL DEFAULT false;
ALTER TABLE clients DROP CONSTRAINT clients_email_key, DROP CONSTRAINT clients_phone_key;
CREATE UNIQUE INDEX clients_email_visible ON clients(email) WHERE NOT deleted;
CREATE UNIQUE INDEX clients_phone_visible ON clients(phone) WHERE NOT deleted;
