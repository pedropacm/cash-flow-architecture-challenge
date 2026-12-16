CREATE TABLE consolidation_progress (
    singleton boolean PRIMARY KEY CHECK (singleton),
    start_date date NOT NULL,
    zone text NOT NULL,
    next_date date NOT NULL CHECK (next_date >= start_date)
);

CREATE TABLE daily_balance (
    id uuid PRIMARY KEY,
    date date NOT NULL UNIQUE,
    previous_balance numeric NOT NULL,
    credits numeric NOT NULL CHECK (credits >= 0),
    debits numeric NOT NULL CHECK (debits <= 0),
    balance numeric NOT NULL,
    CHECK (balance = previous_balance + credits + debits)
);

CREATE TABLE consolidation_divergence (
    date date PRIMARY KEY,
    detected_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reason text NOT NULL,
    expected jsonb,
    actual jsonb
);

CREATE FUNCTION reject_daily_balance_changes() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Persisted daily balances are immutable' USING ERRCODE = '42501';
END;
$$;

CREATE TRIGGER keep_daily_balance_immutable
BEFORE UPDATE OR DELETE OR TRUNCATE ON daily_balance
FOR EACH STATEMENT EXECUTE FUNCTION reject_daily_balance_changes();
