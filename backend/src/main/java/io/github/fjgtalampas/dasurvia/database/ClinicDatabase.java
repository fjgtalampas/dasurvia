package io.github.fjgtalampas.dasurvia.database;

import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * The one way to read and write clinic data (INV-13). Row security hides every row when no clinic is set, which would
 * look like an empty day, so this class raises an error instead.
 */
@Component
public class ClinicDatabase {

    private final JdbcClient jdbc;
    private final TransactionOperations transactions;
    private final ThreadLocal<UUID> current = new ThreadLocal<>();

    ClinicDatabase(JdbcClient jdbc, TransactionOperations transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    /**
     * Runs the work in a new transaction for one clinic. After a database error the transaction is finished, so a second
     * try must call this again, from outside.
     */
    public <T> T inClinic(UUID clinicId, Supplier<T> work) {
        if (clinicId == null) {
            throw new NoClinicSetException();
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("A transaction is already open. Each one belongs to exactly one clinic.");
        }
        return transactions.execute(_ -> {
            // "true" limits the setting to this transaction, so the connection goes back to the pool without it.
            jdbc.sql("SELECT set_config('app.organization_id', ?, true)")
                    .param(clinicId.toString())
                    .query(String.class)
                    .single();
            current.set(clinicId);
            try {
                return work.get();
            } finally {
                current.remove();
            }
        });
    }

    /** The clinic of the open transaction. */
    public UUID clinicId() {
        var clinicId = current.get();
        if (clinicId == null) {
            throw new NoClinicSetException();
        }
        return clinicId;
    }

    /** A statement in the open transaction. It can use {@code :clinicId} without setting it. */
    public StatementSpec sql(String sql) {
        return jdbc.sql(sql).param("clinicId", clinicId());
    }
}
