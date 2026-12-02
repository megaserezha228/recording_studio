CREATE TABLE studio_user(
    id UUID PRIMARY KEY,
    email VARCHAR(100) NOT NULL UNIQUE,
    display_name VARCHAR(100) NOT NULL,
    password_hash VARCHAR(60) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    must_change BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE studio_user_role(user_id UUID, role VARCHAR(12), PRIMARY KEY(user_id,role));
