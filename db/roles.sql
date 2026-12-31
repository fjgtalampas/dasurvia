-- The database users for your computer and for tests (DEC-11). The passwords only protect made-up data.
-- Runs once, as the superuser, when the database is first created.

-- Owns the tables, changes the schema and fills in data. Only this user gets past row security.
CREATE ROLE dasurvia_migrator LOGIN BYPASSRLS PASSWORD 'local-only-migrator';

-- The running app. Never bypasses row security and owns nothing.
CREATE ROLE dasurvia_app LOGIN NOBYPASSRLS PASSWORD 'local-only-app';

ALTER DATABASE dasurvia OWNER TO dasurvia_migrator;
REVOKE ALL ON DATABASE dasurvia FROM PUBLIC;
GRANT CONNECT ON DATABASE dasurvia TO dasurvia_app;
