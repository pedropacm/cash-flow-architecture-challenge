CREATE TABLE financial_calendar (
    singleton boolean PRIMARY KEY CHECK (singleton),
    start_date date NOT NULL,
    zone text NOT NULL
);

GRANT SELECT, INSERT ON financial_calendar TO entries_app;
