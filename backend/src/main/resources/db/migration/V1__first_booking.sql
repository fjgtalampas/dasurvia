-- US-001: what a first booking needs. Run by dasurvia_migrator, never by the app (DEC-11).
--
-- Every key includes organization_id, because uniqueness and foreign key checks ignore row security.
-- NULLIF is needed: after a transaction the setting returns to an empty string, not to null.

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- One clinic business, and the tenant.
CREATE TABLE organization (
  id   uuid PRIMARY KEY,
  slug text NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
  name text NOT NULL CHECK (name <> '')
);

CREATE TABLE branch (
  organization_id uuid NOT NULL REFERENCES organization (id),
  id              uuid NOT NULL,
  name            text NOT NULL CHECK (name <> ''),
  time_zone       text NOT NULL DEFAULT 'Asia/Manila',
  PRIMARY KEY (organization_id, id)
);

CREATE TABLE practitioner (
  organization_id uuid NOT NULL REFERENCES organization (id),
  id              uuid NOT NULL,
  name            text NOT NULL CHECK (name <> ''),
  active          boolean NOT NULL DEFAULT true,
  PRIMARY KEY (organization_id, id)
);

CREATE TABLE service (
  organization_id uuid NOT NULL REFERENCES organization (id),
  id              uuid NOT NULL,
  name            text NOT NULL CHECK (name <> ''),
  -- BR-03: 5 minutes to 8 hours, in 5-minute steps.
  usual_minutes   integer NOT NULL CHECK (usual_minutes BETWEEN 5 AND 480 AND usual_minutes % 5 = 0),
  active          boolean NOT NULL DEFAULT true,
  PRIMARY KEY (organization_id, id)
);

-- Contact details arrive in US-004.
CREATE TABLE client (
  organization_id uuid NOT NULL REFERENCES organization (id),
  id              uuid NOT NULL,
  full_name       text NOT NULL CHECK (full_name <> ''),
  PRIMARY KEY (organization_id, id)
);

-- The table tested in section 7.4 of the plan, plus the service, its saved name and the request fingerprint.
CREATE TABLE appointment (
  organization_id     uuid NOT NULL,
  id                  uuid NOT NULL,
  branch_id           uuid NOT NULL,
  practitioner_id     uuid NOT NULL,
  client_id           uuid NOT NULL,
  service_id          uuid NOT NULL,
  service_name        text NOT NULL,
  request_key         uuid NOT NULL,
  request_fingerprint text NOT NULL CHECK (request_fingerprint ~ '^[0-9a-f]{64}$'),
  starts_at           timestamptz NOT NULL,
  ends_at             timestamptz NOT NULL,
  during              tstzrange GENERATED ALWAYS AS (tstzrange(starts_at, ends_at, '[)')) STORED,
  status              text NOT NULL DEFAULT 'BOOKED'
    CHECK (status IN ('BOOKED', 'CHECKED_IN', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
  version             integer NOT NULL DEFAULT 0,
  PRIMARY KEY (organization_id, id),
  CONSTRAINT appointment_request_key_once UNIQUE (organization_id, request_key),
  CHECK (ends_at > starts_at),
  FOREIGN KEY (organization_id, branch_id)       REFERENCES branch (organization_id, id),
  FOREIGN KEY (organization_id, practitioner_id) REFERENCES practitioner (organization_id, id),
  FOREIGN KEY (organization_id, client_id)       REFERENCES client (organization_id, id),
  FOREIGN KEY (organization_id, service_id)      REFERENCES service (organization_id, id),
  -- INV-02 and INV-03. The app reads these two names to explain a refusal.
  CONSTRAINT appointment_practitioner_free EXCLUDE USING gist
    (organization_id WITH =, practitioner_id WITH =, during WITH &&)
    WHERE (status IN ('BOOKED', 'CHECKED_IN', 'COMPLETED')),
  CONSTRAINT appointment_client_free EXCLUDE USING gist
    (organization_id WITH =, client_id WITH =, during WITH &&)
    WHERE (status IN ('BOOKED', 'CHECKED_IN', 'COMPLETED'))
);

-- The day's list of a branch.
CREATE INDEX appointment_day ON appointment (organization_id, branch_id, starts_at);

-- The history. Old times and status arrive with the first card that changes an appointment.
CREATE TABLE audit_event (
  organization_id uuid NOT NULL REFERENCES organization (id),
  id              uuid NOT NULL,
  occurred_at     timestamptz NOT NULL,
  actor_type      text NOT NULL CHECK (actor_type IN ('MEMBER', 'OPERATOR', 'JOB')),
  actor_id        uuid NOT NULL,
  action          text NOT NULL,
  appointment_id  uuid,
  new_starts_at   timestamptz,
  new_ends_at     timestamptz,
  new_status      text,
  request_key     uuid,
  PRIMARY KEY (organization_id, id),
  FOREIGN KEY (organization_id, appointment_id) REFERENCES appointment (organization_id, id)
);

-- Row security (DEC-03). FORCE applies it to the table owner too.
ALTER TABLE organization ENABLE ROW LEVEL SECURITY;
ALTER TABLE organization FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON organization
  USING      (id = NULLIF(current_setting('app.organization_id', true), '')::uuid)
  WITH CHECK (id = NULLIF(current_setting('app.organization_id', true), '')::uuid);

DO $$
DECLARE
  clinic_table text;
BEGIN
  FOREACH clinic_table IN ARRAY
    ARRAY['branch', 'practitioner', 'service', 'client', 'appointment', 'audit_event']
  LOOP
    EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', clinic_table);
    EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', clinic_table);
    EXECUTE format($policy$
      CREATE POLICY tenant_isolation ON %I
        USING      (organization_id = NULLIF(current_setting('app.organization_id', true), '')::uuid)
        WITH CHECK (organization_id = NULLIF(current_setting('app.organization_id', true), '')::uuid)
      $policy$, clinic_table);
  END LOOP;
END
$$;

-- What the app may do. Each card adds only what it needs.
GRANT SELECT ON organization, branch, practitioner, service, client, appointment TO dasurvia_app;
GRANT INSERT ON appointment, audit_event TO dasurvia_app;
-- PostgreSQL allows a row lock (FOR UPDATE) only to a user who may update at least one column.
GRANT UPDATE (active) ON practitioner TO dasurvia_app;
GRANT UPDATE (full_name) ON client TO dasurvia_app;
