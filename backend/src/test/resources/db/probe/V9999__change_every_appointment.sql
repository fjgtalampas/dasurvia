-- Only for tests: what a migration that changes data has to look like.

-- Without this line, a user who can't bypass row security would change 0 rows and see no error.
SET LOCAL row_security = off;

DO $$
DECLARE
  expected bigint;
  changed  bigint;
BEGIN
  SELECT count(*) INTO expected FROM appointment;
  UPDATE appointment SET service_name = 'Changed by the probe';
  GET DIAGNOSTICS changed = ROW_COUNT;
  IF changed <> expected THEN
    RAISE EXCEPTION 'changed % of % appointments', changed, expected;
  END IF;
END
$$;
