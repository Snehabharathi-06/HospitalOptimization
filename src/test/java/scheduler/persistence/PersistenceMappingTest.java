package scheduler.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import scheduler.Priority;

/**
 * Checks the entities and repositories against a real (in-memory H2) database:
 * data survives a save and reload, and the tables and columns have the names the MySQL schema uses.
 */
@DataJpaTest
class PersistenceMappingTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    private DoctorEntity doctorWithTwoPeriods() {
        DoctorEntity doctor = new DoctorEntity("Dr. Rao", "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), true);
        doctor.getUnavailablePeriods().add(new UnavailablePeriod(
                LocalDateTime.of(2026, 10, 13, 10, 0), LocalDateTime.of(2026, 10, 13, 11, 0)));
        doctor.getUnavailablePeriods().add(new UnavailablePeriod(
                LocalDateTime.of(2026, 10, 13, 12, 0), LocalDateTime.of(2026, 10, 13, 12, 30)));
        return doctor;
    }

    private AppointmentEntity urgentAppointment() {
        return new AppointmentEntity(101, "Cardiology", LocalDateTime.of(2026, 10, 13, 10, 0), 30, Priority.URGENT, 45);
    }

    /** Sends pending changes to the database and empties the cache, so the next read really queries the database. */
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private Object scalar(String sql, Object parameter) {
        return entityManager.getEntityManager().createNativeQuery(sql).setParameter(1, parameter).getSingleResult();
    }

    private List<String> columnsOf(String table) {
        List<?> rows = entityManager.getEntityManager()
                .createNativeQuery("select lower(column_name) from information_schema.columns where lower(table_name) = ?1")
                .setParameter(1, table)
                .getResultList();
        return rows.stream().map(Object::toString).toList();
    }

    @Test
    void doctorIsReadBackFromTheDatabaseWithAllFieldsAndPeriods() {
        Integer id = doctorRepository.saveAndFlush(doctorWithTwoPeriods()).getId();
        reload();

        DoctorEntity loaded = doctorRepository.findById(id).orElseThrow();

        assertEquals("Dr. Rao", loaded.getName());
        assertEquals("Cardiology", loaded.getSpecialization());
        assertEquals(LocalTime.of(9, 0), loaded.getWorkStart());
        assertEquals(LocalTime.of(13, 0), loaded.getWorkEnd());
        assertTrue(loaded.isOnLeave());
        assertEquals(2, loaded.getUnavailablePeriods().size());
    }

    @Test
    void appointmentIsReadBackFromTheDatabaseWithAllFields() {
        Integer id = appointmentRepository.saveAndFlush(urgentAppointment()).getId();
        reload();

        AppointmentEntity loaded = appointmentRepository.findById(id).orElseThrow();

        assertEquals(101, loaded.getPatientId());
        assertEquals("Cardiology", loaded.getSpecialization());
        assertEquals(LocalDateTime.of(2026, 10, 13, 10, 0), loaded.getRequestedTime());
        assertEquals(30, loaded.getDurationMinutes());
        assertEquals(Priority.URGENT, loaded.getPriority());
        assertEquals(45, loaded.getWaitingMinutes());
    }

    @Test
    void priorityIsStoredAsReadableTextNotAsANumber() {
        Integer id = appointmentRepository.saveAndFlush(urgentAppointment()).getId();

        // cast keeps the check independent of how a given database declares enum columns
        Object stored = scalar("select cast(priority as varchar(20)) from appointments where id = ?1", id);

        assertEquals("URGENT", stored.toString());
    }

    @Test
    void unavailablePeriodsAreStoredInTheirOwnTableLinkedToTheDoctor() {
        Integer id = doctorRepository.saveAndFlush(doctorWithTwoPeriods()).getId();

        Object rows = scalar("select count(*) from doctor_unavailable_periods where doctor_id = ?1", id);

        assertEquals(2, ((Number) rows).intValue());
    }

    @Test
    void tablesAndColumnsMatchTheMySqlSchema() {
        List<String> doctors = columnsOf("doctors");
        List<String> appointments = columnsOf("appointments");
        List<String> periods = columnsOf("doctor_unavailable_periods");

        assertTrue(doctors.containsAll(List.of("id", "name", "specialization", "work_start", "work_end", "on_leave")),
                "doctors columns found: " + doctors);
        assertTrue(appointments.containsAll(List.of("id", "patient_id", "specialization", "requested_time",
                "duration_minutes", "priority", "waiting_minutes")), "appointments columns found: " + appointments);
        assertTrue(periods.containsAll(List.of("doctor_id", "period_from", "period_to")),
                "doctor_unavailable_periods columns found: " + periods);
    }

    @Test
    void unknownIdIsEmptyNotAnError() {
        assertTrue(doctorRepository.findById(9999).isEmpty());
        assertTrue(appointmentRepository.findById(9999).isEmpty());
    }
}
