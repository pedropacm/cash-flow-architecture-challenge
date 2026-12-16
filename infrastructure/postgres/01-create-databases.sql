\getenv entries_password ENTRIES_DB_PASSWORD
\getenv consolidation_password CONSOLIDATION_DB_PASSWORD

CREATE ROLE entries LOGIN PASSWORD :'entries_password';
CREATE ROLE consolidation LOGIN PASSWORD :'consolidation_password';

CREATE DATABASE entries OWNER entries;
CREATE DATABASE consolidation OWNER consolidation;

REVOKE CONNECT ON DATABASE entries FROM PUBLIC;
REVOKE CONNECT ON DATABASE consolidation FROM PUBLIC;
REVOKE CONNECT ON DATABASE postgres FROM PUBLIC;
REVOKE CONNECT ON DATABASE template1 FROM PUBLIC;
