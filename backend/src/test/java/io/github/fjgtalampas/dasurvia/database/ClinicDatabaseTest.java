package io.github.fjgtalampas.dasurvia.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariDataSource;
import io.github.fjgtalampas.dasurvia.TestClinic;
import io.github.fjgtalampas.dasurvia.TestDatabase;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** The pool holds one connection, so every step below really reuses the one before it. */
class ClinicDatabaseTest {

    private HikariDataSource pool;
    private JdbcClient unguarded;
    private ClinicDatabase database;
    private TestClinic first;
    private TestClinic second;

    @BeforeEach
    void connect() {
        pool = TestDatabase.appPool(1);
        unguarded = JdbcClient.create(pool);
        database = new ClinicDatabase(unguarded, new TransactionTemplate(new DataSourceTransactionManager(pool)));
        first = TestClinic.create();
        second = TestClinic.create();
    }

    @AfterEach
    void disconnect() {
        pool.close();
    }

    /** TC-23, and the app's half of Accept when 7. */
    @Test
    void clinicDataWithoutAClinicIsAnErrorNotAnEmptyList() {
        assertThatExceptionOfType(NoClinicSetException.class)
                .isThrownBy(() -> database.sql("SELECT id FROM client").query(UUID.class).list());
        assertThatExceptionOfType(NoClinicSetException.class).isThrownBy(() -> database.clinicId());
        assertThatThrownBy(() -> database.inClinic(null, () -> 1)).isInstanceOf(NoClinicSetException.class);
    }

    /** TC-13. */
    @Test
    void theClinicNeverLeaksIntoTheNextTransactionOnTheSameConnection() {
        assertThat(clinicSeenIn(first)).isEqualTo(first.id());
        assertNothingIsLeft();

        assertThatThrownBy(() -> database.inClinic(first.id(), () -> database.sql("SELECT 1/0").query(Integer.class).single()))
                .isInstanceOf(DataAccessException.class);
        assertNothingIsLeft();
        assertThat(clinicSeenIn(second)).isEqualTo(second.id());

        assertThatIllegalStateException().isThrownBy(() -> database.inClinic(first.id(), () -> {
            throw new IllegalStateException("roll back");
        }));
        assertNothingIsLeft();
        assertThat(clinicSeenIn(second)).isEqualTo(second.id());
        assertThat(clinicSeenIn(first)).isEqualTo(first.id());
    }

    @Test
    void oneTransactionCannotReachIntoASecondClinic() {
        assertThatIllegalStateException()
                .isThrownBy(() -> database.inClinic(first.id(), () -> database.inClinic(second.id(), () -> 1)))
                .withMessageContaining("already open");
        assertNothingIsLeft();
    }

    @Test
    void idsAreVersion7AndSortByTime() throws InterruptedException {
        var earlier = UuidV7.next();
        Thread.sleep(2);
        var later = UuidV7.next();

        assertThat(earlier.version()).isEqualTo(7);
        assertThat(earlier.variant()).isEqualTo(2);
        assertThat(later.toString()).isGreaterThan(earlier.toString());
        assertThat(Math.abs((earlier.getMostSignificantBits() >>> 16) - System.currentTimeMillis())).isLessThan(5_000);
    }

    private UUID clinicSeenIn(TestClinic clinic) {
        return database.inClinic(clinic.id(), () -> database.sql("SELECT DISTINCT organization_id FROM client")
                .query(UUID.class)
                .single());
    }

    private void assertNothingIsLeft() {
        assertThatExceptionOfType(NoClinicSetException.class).isThrownBy(() -> database.clinicId());
        assertThat(unguarded.sql("SELECT count(*) FROM client").query(Long.class).single()).isZero();
    }
}
