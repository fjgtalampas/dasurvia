package io.github.fjgtalampas.dasurvia.database;

import org.postgresql.util.PSQLException;
import org.springframework.dao.DataAccessException;

/** Why PostgreSQL refused a statement: its error code, and the constraint if there was one. */
public record Refusal(String code, String constraint) {

    public static final String OVERLAP = "23P01";
    public static final String DUPLICATE = "23505";
    public static final String DEADLOCK = "40P01";

    public static Refusal of(DataAccessException failure) {
        if (failure.getMostSpecificCause() instanceof PSQLException refused) {
            var details = refused.getServerErrorMessage();
            return new Refusal(refused.getSQLState(), details == null ? null : details.getConstraint());
        }
        return new Refusal(null, null);
    }

    public boolean is(String expectedCode) {
        return expectedCode.equals(code);
    }

    public boolean is(String expectedCode, String expectedConstraint) {
        return is(expectedCode) && expectedConstraint.equals(constraint);
    }
}
