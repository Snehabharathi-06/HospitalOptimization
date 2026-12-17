package scheduler.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import scheduler.Priority;

/**
 * Checks BookingEntity and BookingRepository against an in-memory H2 database (no MySQL needed):
 * data survives a save and reload, the two fetch queries load what they promise,
 * and the database itself refuses a second booking for the same appointment.
 */
@DataJpaTest
class BookingMappingTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private BookingRepository bookingRepository;

    // ---------- helpers ----------

    private static LocalDateTime at(int hour, int minute) {
        return LocalDateTime.of(2026, 10, 13, hour, minute);
    }

    private DoctorEntity doctor(String name) {
        return doctorRepository.saveAndFlush(
                new DoctorEntity(name, "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), false));
    }

    private AppointmentEntity appointment(int patientId) {
        return appointmentRepository.saveAndFlush(
                new AppointmentEntity(patientId, "Cardiology", at(10, 0), 30, Priority.URGENT, 45));
    }

    private BookingEntity booking(AppointmentEntity appointment, DoctorEntity doctor, int hour, int minute) {
        return bookingRepository.saveAndFlush(
                new BookingEntity(appointment, doctor, at(hour, minute), at(hour, minute).plusMinutes(30)));
    }

    /** Sends pending changes to the database and empties the cache, so the next read really queries the database. */
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private Object scalar(String sql, Object parameter) {
        return entityManager.getEntityManager().createNativeQuery(sql).setParameter(1, parameter).getSingleResult();
    }

    // ---------- reading back ----------

    @Test
    void bookingIsReadBackWithAllFieldsAndItsDoctorAndAppointmentAreLoaded() {
        Integer id = booking(appointment(101), doctor("Dr. Rao"), 10, 0).getId();
        reload();

        BookingEntity loaded = bookingRepository.findByIdWithDetails(id).orElseThrow();

        assertEquals(at(10, 0), loaded.getStartTime());
        assertEquals(at(10, 30), loaded.getEndTime());
        assertEquals("Dr. Rao", loaded.getDoctor().getName());
        assertEquals(101, loaded.getAppointment().getPatientId());
        // "join fetch" must have loaded both related rows already, not left them to be loaded later
        assertTrue(Hibernate.isInitialized(loaded.getDoctor()));
        assertTrue(Hibernate.isInitialized(loaded.getAppointment()));
    }

    @Test
    void plainFindByIdLeavesDoctorAndAppointmentToBeLoadedLater() {
        Integer id = booking(appointment(101), doctor("Dr. Rao"), 10, 0).getId();
        reload();

        // contrast with the test above: the ordinary lookup does NOT load them,
        // which is why the service uses the "withDetails" queries
        BookingEntity loaded = bookingRepository.findById(id).orElseThrow();

        assertFalse(Hibernate.isInitialized(loaded.getDoctor()));
        assertFalse(Hibernate.isInitialized(loaded.getAppointment()));
    }

    @Test
    void findAllWithDetailsReturnsEarliestFirstThenLowerIdFirst() {
        DoctorEntity rao = doctor("Dr. Rao");
        DoctorEntity shah = doctor("Dr. Shah");
        AppointmentEntity first = appointment(1);
        AppointmentEntity second = appointment(2);
        AppointmentEntity third = appointment(3);
        // saved in this order, so their IDs increase: late (11:00), earlyA (09:00), earlyB (09:00)
        booking(first, rao, 11, 0);
        booking(second, rao, 9, 0);
        booking(third, shah, 9, 0);
        reload();

        List<BookingEntity> all = bookingRepository.findAllWithDetails();

        assertEquals(3, all.size());
        // both 09:00 bookings come first (the one saved earlier before the later one), then 11:00
        assertEquals(second.getId(), all.get(0).getAppointment().getId());
        assertEquals(third.getId(), all.get(1).getAppointment().getId());
        assertEquals(first.getId(), all.get(2).getAppointment().getId());
        for (BookingEntity b : all) {
            assertTrue(Hibernate.isInitialized(b.getDoctor()));
            assertTrue(Hibernate.isInitialized(b.getAppointment()));
        }
    }

    @Test
    void findByIdWithDetailsForAnUnknownIdIsEmptyNotAnError() {
        assertTrue(bookingRepository.findByIdWithDetails(9999).isEmpty());
    }

    // ---------- the unique appointment constraint ----------

    @Test
    void secondBookingForTheSameAppointmentIsRefusedByTheDatabase() {
        AppointmentEntity appointment = appointment(101);
        DoctorEntity doctor = doctor("Dr. Rao");
        booking(appointment, doctor, 10, 0);

        // same appointment, even at a different, perfectly free time: still refused
        BookingEntity duplicate = new BookingEntity(appointment, doctor, at(12, 0), at(12, 30));

        assertThrows(DataIntegrityViolationException.class, () -> bookingRepository.saveAndFlush(duplicate));
    }

    @Test
    void oneDoctorMayHaveSeveralBookingsBecauseTheUniqueKeyIsOnTheAppointmentOnly() {
        DoctorEntity doctor = doctor("Dr. Rao");
        booking(appointment(1), doctor, 9, 0);
        booking(appointment(2), doctor, 10, 0);
        booking(appointment(3), doctor, 11, 0);
        reload();

        assertEquals(3, bookingRepository.findAllWithDetails().size());
    }

    // ---------- table layout ----------

    @Test
    void bookingsTableHasTheExpectedColumnsAndNamedUniqueConstraint() {
        booking(appointment(101), doctor("Dr. Rao"), 10, 0);

        List<?> columns = entityManager.getEntityManager()
                .createNativeQuery("select lower(column_name) from information_schema.columns where lower(table_name) = ?1")
                .setParameter(1, "bookings")
                .getResultList();
        List<String> names = columns.stream().map(Object::toString).toList();
        Object uniqueConstraints = scalar(
                "select count(*) from information_schema.table_constraints "
                        + "where lower(table_name) = 'bookings' and lower(constraint_name) = ?1",
                "uk_bookings_appointment");

        assertTrue(names.containsAll(List.of("id", "appointment_id", "doctor_id", "start_time", "end_time")),
                "bookings columns found: " + names);
        assertEquals(1, ((Number) uniqueConstraints).intValue());
    }
}
