\getenv entries_app_password ENTRIES_APP_DB_PASSWORD

SELECT 'CREATE ROLE entries_app LOGIN' WHERE NOT EXISTS (
    SELECT 1 FROM pg_roles WHERE rolname = 'entries_app'
)
\gexec
ALTER ROLE entries_app PASSWORD :'entries_app_password';
GRANT CONNECT ON DATABASE entries TO entries_app;
