package scheduler.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import scheduler.Priority;
import scheduler.api.AppointmentRequest;
import scheduler.api.AppointmentResponse;

/** Runs the real service and repository against an in-memory H2 database (no MySQL needed). */
@DataJpaTest
@Import(AppointmentService.class)
class AppointmentServiceTest {

    @Autowired
    private AppointmentService service;

    @Autowired
    private TestEntityManager entityManager;

    private AppointmentRequest request(Priority priority, Integer waitingMinutes) {
        return new AppointmentRequest(101, "Cardiology", LocalDateTime.of(2026, 10, 13, 10, 0), 30, priority, waitingMinutes);
    }

    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void createdAppointmentIsStoredWithAllFields() {
        AppointmentResponse created = service.create(request(Priority.URGENT, 45));
        reload();

        AppointmentResponse loaded = service.get(created.id());

        assertEquals(101, loaded.patientId());
        assertEquals("Cardiology", loaded.specialization());
        assertEquals("2026-10-13T10:00", loaded.requestedTime());
        assertEquals(30, loaded.durationMinutes());
        assertEquals("URGENT", loaded.priority());
        assertEquals(45, loaded.waitingMinutes());
    }

    @Test
    void missingWaitingMinutesDefaultsToZero() {
        AppointmentResponse created = service.create(request(Priority.ROUTINE, null));
        reload();

        assertEquals(0, service.get(created.id()).waitingMinutes());
    }

    @Test
    void updateReplacesAllFields() {
        int id = service.create(request(Priority.ROUTINE, 0)).id();
        reload();

        service.update(id, new AppointmentRequest(202, "Dermatology",
                LocalDateTime.of(2026, 10, 14, 15, 30), 20, Priority.EMERGENCY, 5));
        reload();

        AppointmentResponse loaded = service.get(id);
        assertEquals(202, loaded.patientId());
        assertEquals("Dermatology", loaded.specialization());
        assertEquals("2026-10-14T15:30", loaded.requestedTime());
        assertEquals(20, loaded.durationMinutes());
        assertEquals("EMERGENCY", loaded.priority());
        assertEquals(5, loaded.waitingMinutes());
    }

    @Test
    void listReturnsEveryStoredAppointment() {
        service.create(request(Priority.ROUTINE, 0));
        service.create(request(Priority.URGENT, 10));
        reload();

        assertEquals(2, service.list().size());
    }

    @Test
    void unknownIdThrowsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> service.get(9999));
        assertThrows(ResourceNotFoundException.class, () -> service.update(9999, request(Priority.ROUTINE, 0)));
    }
}
