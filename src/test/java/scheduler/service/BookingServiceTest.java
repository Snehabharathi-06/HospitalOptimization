package scheduler.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import scheduler.Priority;
import scheduler.api.BookingResponse;
import scheduler.persistence.AppointmentEntity;
import scheduler.persistence.BookingEntity;
import scheduler.persistence.BookingRepository;
import scheduler.persistence.DoctorEntity;

/**
 * Unit tests for BookingService with a mocked BookingRepository: no Spring and no database.
 * (How the two repository queries behave against a real database is covered by BookingMappingTest.)
 * The expected responses are written out by hand, so the tests do not just repeat the production code.
 */
@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository repository;

    private BookingService service;

    @BeforeEach
    void setUp() {
        service = new BookingService(repository);
    }

    // ---------- helpers ----------

    private static LocalDateTime at(int hour, int minute) {
        return LocalDateTime.of(2026, 10, 13, hour, minute);
    }

    private static <T> T withId(T entity, int id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    /**
     * A saved booking for an URGENT, 30-minute Cardiology appointment that was REQUESTED for 10:00,
     * confirmed to start at startHour:startMinute with the given doctor.
     */
    private static BookingEntity booking(int bookingId, int appointmentId, int patientId,
                                         int doctorId, String doctorName, int startHour, int startMinute) {
        DoctorEntity doctor = withId(
                new DoctorEntity(doctorName, "Cardiology", LocalTime.of(9, 0), LocalTime.of(13, 0), false), doctorId);
        AppointmentEntity appointment = withId(
                new AppointmentEntity(patientId, "Cardiology", at(10, 0), 30, Priority.URGENT, 45), appointmentId);
        return withId(new BookingEntity(appointment, doctor, at(startHour, startMinute),
                at(startHour, startMinute).plusMinutes(30)), bookingId);
    }

    private static BookingResponse expected(int id, int appointmentId, int patientId, int doctorId, String doctorName,
                                            String start, String end, boolean moved) {
        return new BookingResponse(id, appointmentId, patientId, "URGENT", "Cardiology", 30,
                "2026-10-13T10:00", doctorId, doctorName, start, end, moved);
    }

    // ---------- list() ----------

    @Test
    void listReturnsOneResponsePerBookingInTheOrderTheRepositoryGaveThem() {
        // deliberately not sorted by ID: the service must not reorder what the repository returns
        when(repository.findAllWithDetails()).thenReturn(List.of(
                booking(2, 12, 202, 1, "Dr. Rao", 10, 0),      // confirmed exactly as requested
                booking(1, 11, 201, 2, "Dr. Shah", 11, 30)));  // moved from the requested 10:00

        List<BookingResponse> result = service.list();

        assertEquals(List.of(
                expected(2, 12, 202, 1, "Dr. Rao", "2026-10-13T10:00", "2026-10-13T10:30", false),
                expected(1, 11, 201, 2, "Dr. Shah", "2026-10-13T11:30", "2026-10-13T12:00", true)),
                result);
    }

    @Test
    void listReturnsAnEmptyListWhenThereAreNoBookings() {
        when(repository.findAllWithDetails()).thenReturn(List.of());

        assertTrue(service.list().isEmpty());
    }

    @Test
    void listUsesOnlyTheFindAllWithDetailsQuery() {
        when(repository.findAllWithDetails()).thenReturn(List.of(booking(1, 11, 201, 1, "Dr. Rao", 10, 0)));

        service.list();

        verify(repository).findAllWithDetails();
        verifyNoMoreInteractions(repository);   // no plain findAll(), which would leave lazy fields unloaded
    }

    // ---------- get(id) ----------

    @Test
    void getReturnsTheMatchingBookingAsAResponse() {
        when(repository.findByIdWithDetails(5)).thenReturn(Optional.of(booking(5, 8, 101, 3, "Dr. Rao", 10, 30)));

        BookingResponse result = service.get(5);

        assertEquals(expected(5, 8, 101, 3, "Dr. Rao", "2026-10-13T10:30", "2026-10-13T11:00", true), result);
    }

    @Test
    void getUsesOnlyTheFindByIdWithDetailsQueryWithTheExactId() {
        when(repository.findByIdWithDetails(5)).thenReturn(Optional.of(booking(5, 8, 101, 3, "Dr. Rao", 10, 0)));

        service.get(5);

        verify(repository).findByIdWithDetails(5);
        verifyNoMoreInteractions(repository);   // no plain findById(), which would leave lazy fields unloaded
    }

    @Test
    void getThrowsResourceNotFoundExceptionForAnUnknownId() {
        when(repository.findByIdWithDetails(99)).thenReturn(Optional.empty());

        ResourceNotFoundException error = assertThrows(ResourceNotFoundException.class, () -> service.get(99));

        assertEquals("Booking 99 not found", error.getMessage());
        verify(repository).findByIdWithDetails(99);
        verifyNoMoreInteractions(repository);
    }

    // ---------- transactions ----------

    @Test
    void bothMethodsRunInAReadOnlyTransaction() throws NoSuchMethodException {
        // The doctor and appointment are lazy: they must be read while the transaction is open,
        // and a read-only transaction cannot change data by accident.
        Transactional onList = BookingService.class.getMethod("list").getAnnotation(Transactional.class);
        Transactional onGet = BookingService.class.getMethod("get", int.class).getAnnotation(Transactional.class);

        assertNotNull(onList, "list() must be @Transactional");
        assertNotNull(onGet, "get(int) must be @Transactional");
        assertTrue(onList.readOnly());
        assertTrue(onGet.readOnly());
    }
}