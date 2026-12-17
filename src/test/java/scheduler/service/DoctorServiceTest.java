package scheduler.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import scheduler.api.DoctorRequest;
import scheduler.api.DoctorResponse;

/** Runs the real service and repository against an in-memory H2 database (no MySQL needed). */
@DataJpaTest
@Import(DoctorService.class)
class DoctorServiceTest {

    @Autowired
    private DoctorService service;

    @Autowired
    private TestEntityManager entityManager;

    private DoctorRequest request(String name, boolean onLeave, List<DoctorRequest.PeriodRequest> periods) {
        return new DoctorRequest(name, "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), onLeave, periods);
    }

    private DoctorRequest.PeriodRequest period(int fromHour, int toHour) {
        return new DoctorRequest.PeriodRequest(
                LocalDateTime.of(2026, 10, 13, fromHour, 0), LocalDateTime.of(2026, 10, 13, toHour, 0));
    }

    /** Forces the data to the database and empties the cache, so the next read really queries the database. */
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void createdDoctorIsStoredWithUnavailablePeriods() {
        DoctorResponse created = service.create(request("Dr. Rao", false, List.of(period(10, 11))));
        reload();

        DoctorResponse loaded = service.get(created.id());

        assertEquals("Dr. Rao", loaded.name());
        assertEquals("Cardiology", loaded.specialization());
        assertEquals("09:00", loaded.workStart());
        assertEquals("13:00", loaded.workEnd());
        assertFalse(loaded.onLeave());
        assertEquals(1, loaded.unavailablePeriods().size());
        assertEquals("2026-10-13T10:00", loaded.unavailablePeriods().get(0).from());
        assertEquals("2026-10-13T11:00", loaded.unavailablePeriods().get(0).to());
    }

    @Test
    void missingOptionalFieldsUseDefaults() {
        DoctorResponse created = service.create(request("Dr. Shah", false, null));
        reload();

        DoctorResponse loaded = service.get(created.id());

        assertFalse(loaded.onLeave());
        assertTrue(loaded.unavailablePeriods().isEmpty());
    }

    @Test
    void updateReplacesAllFieldsIncludingPeriods() {
        int id = service.create(request("Dr. Rao", false, List.of(period(10, 11)))).id();
        reload();

        service.update(id, request("Dr. Rao Kumar", true, List.of(period(11, 12), period(12, 13))));
        reload();

        DoctorResponse loaded = service.get(id);
        assertEquals("Dr. Rao Kumar", loaded.name());
        assertTrue(loaded.onLeave());
        assertEquals(2, loaded.unavailablePeriods().size());
    }

    @Test
    void updateCanRemoveAllPeriods() {
        int id = service.create(request("Dr. Rao", false, List.of(period(10, 11)))).id();
        reload();

        service.update(id, request("Dr. Rao", false, List.of()));
        reload();

        assertTrue(service.get(id).unavailablePeriods().isEmpty());
    }

    @Test
    void listReturnsEveryStoredDoctor() {
        service.create(request("Dr. Rao", false, null));
        service.create(request("Dr. Shah", false, null));
        reload();

        assertEquals(2, service.list().size());
    }

    @Test
    void unknownIdThrowsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> service.get(9999));
        assertThrows(ResourceNotFoundException.class, () -> service.update(9999, request("Dr. X", false, null)));
    }
}
