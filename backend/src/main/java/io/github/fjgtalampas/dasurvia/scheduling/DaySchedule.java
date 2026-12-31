package io.github.fjgtalampas.dasurvia.scheduling;

import io.github.fjgtalampas.dasurvia.clinic.ClinicDirectory.Branch;
import io.github.fjgtalampas.dasurvia.database.ClinicDatabase;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/** Reads a branch's day. The caller has already opened the clinic's transaction. */
@Component
class DaySchedule {

    private final ClinicDatabase database;

    DaySchedule(ClinicDatabase database) {
        this.database = database;
    }

    List<Appointment> of(Branch branch, LocalDate date) {
        return database.sql("SELECT " + AppointmentRows.COLUMNS + " FROM appointment a " + AppointmentRows.NAMES
                        + """
                         WHERE a.organization_id = :clinicId AND a.branch_id = :branchId
                           AND a.starts_at >= :dayStart AND a.starts_at < :nextDayStart
                         ORDER BY a.starts_at, p.name, a.id
                        """)
                .param("branchId", branch.id())
                .param("dayStart", date.atStartOfDay(branch.timeZone()).toOffsetDateTime())
                .param("nextDayStart", date.plusDays(1).atStartOfDay(branch.timeZone()).toOffsetDateTime())
                .query(AppointmentRows::read)
                .list();
    }
}
