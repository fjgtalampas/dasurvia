package io.github.fjgtalampas.dasurvia.scheduling;

import io.github.fjgtalampas.dasurvia.audit.Actor;
import io.github.fjgtalampas.dasurvia.database.ClinicDatabase;
import io.github.fjgtalampas.dasurvia.database.Refusal;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Reason;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Refused;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/**
 * Books a visit, following section 7.3 of the plan. The database refuses a double booking. This class turns that refusal
 * into an answer, and makes a repeated request safe.
 */
@Service
public class BookingService {

    private static final int TRIES = 2;

    private final ClinicDatabase database;
    private final BookingTransaction transaction;

    BookingService(ClinicDatabase database, BookingTransaction transaction) {
        this.database = database;
        this.transaction = transaction;
    }

    public BookingResult book(UUID clinicId, Actor actor, BookingRequest request) {
        for (int attempt = 1; ; attempt++) {
            try {
                return database.inClinic(clinicId, () -> transaction.book(actor, request));
            } catch (DataAccessException failure) {
                // The transaction is finished here. Anything below that needs the database starts a new one.
                var refusal = Refusal.of(failure);
                if (refusal.is(Refusal.OVERLAP, "appointment_practitioner_free")) {
                    return new Refused(Reason.SLOT_TAKEN);
                }
                if (refusal.is(Refusal.OVERLAP, "appointment_client_free")) {
                    return new Refused(Reason.CLIENT_BUSY);
                }
                if (refusal.is(Refusal.DUPLICATE, "appointment_request_key_once")) {
                    return database.inClinic(clinicId, () -> transaction.findEarlier(actor, request))
                            .orElseThrow(() -> failure);
                }
                if (!refusal.is(Refusal.DEADLOCK)) {
                    throw failure;
                }
                if (attempt == TRIES) {
                    return new Refused(Reason.SLOT_TAKEN);
                }
            }
        }
    }
}
