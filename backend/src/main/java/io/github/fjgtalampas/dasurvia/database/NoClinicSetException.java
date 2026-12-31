package io.github.fjgtalampas.dasurvia.database;

/** Someone tried to use clinic data without saying which clinic. This is always a mistake in the code. */
public class NoClinicSetException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    NoClinicSetException() {
        super("No clinic is set. Use ClinicDatabase.inClinic(…) around all work on clinic data.");
    }
}
