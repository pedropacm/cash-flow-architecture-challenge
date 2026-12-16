CREATE TABLE user_account (
    id uuid PRIMARY KEY,
    name text NOT NULL CHECK (btrim(name) <> ''),
    email text NOT NULL CHECK (btrim(email) <> ''),
    login text NOT NULL UNIQUE CHECK (btrim(login) <> ''),
    password_hash text NOT NULL,
    role text NOT NULL CHECK (role IN ('EMPLOYEE', 'ACCOUNTANT', 'MANAGER'))
);

CREATE TABLE financial_day (
    date date PRIMARY KEY,
    status text NOT NULL DEFAULT 'OPEN',
    closed_at timestamptz,
    CHECK ((status = 'OPEN' AND closed_at IS NULL) OR (status = 'CLOSED' AND closed_at IS NOT NULL))
);

CREATE TABLE financial_entry (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES user_account (id),
    date date NOT NULL REFERENCES financial_day (date),
    creation_date timestamptz NOT NULL,
    value numeric NOT NULL,
    nature text NOT NULL,
    description text NOT NULL CHECK (btrim(description) <> ''),
    idempotency_key varchar(128) NOT NULL,
    UNIQUE (user_id, idempotency_key),
    CHECK (value NOT IN ('NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric)),
    CHECK ((nature = 'CREDIT' AND value > 0) OR (nature = 'DEBIT' AND value < 0))
);

CREATE INDEX financial_entry_date_idx ON financial_entry (date, id);

GRANT USAGE ON SCHEMA public TO entries_app;
GRANT SELECT ON user_account TO entries_app;
GRANT SELECT, INSERT ON financial_day TO entries_app;
GRANT UPDATE (status, closed_at) ON financial_day TO entries_app;
GRANT SELECT, INSERT ON financial_entry TO entries_app;
